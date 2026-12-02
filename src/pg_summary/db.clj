(ns pg-summary.db
  "Database access: connection settings and the query the summary needs.
  Everything that talks to Postgres lives here; the rest of the code works
  on the plain maps these functions return."
  (:require [next.jdbc :as jdbc]
            [next.jdbc.result-set :as rs]))

(def defaults
  "Connection settings used when an environment variable is not set.
  They match docker-compose.yml, so the tool works out of the box."
  {"PGHOST"     "localhost"
   "PGPORT"     "5433"
   "PGDATABASE" "shop"
   "PGUSER"     "demo"
   "PGPASSWORD" "demo"})

(defn db-spec
  "Builds a next.jdbc db-spec from an environment map (variable name -> value),
  falling back to `defaults` for anything missing."
  [env]
  (let [env (merge defaults env)]
    {:dbtype   "postgresql"
     :host     (get env "PGHOST")
     :port     (parse-long (get env "PGPORT"))
     :dbname   (get env "PGDATABASE")
     :user     (get env "PGUSER")
     :password (get env "PGPASSWORD")}))

(defn datasource
  "A next.jdbc datasource for `spec`. Each query opens and closes its own
  connection, which is all a short-lived command-line tool needs."
  [spec]
  (jdbc/get-datasource spec))

(def ^:private order-lines-sql
  ;; One row per product in an order. The date is taken in UTC so the
  ;; results don't depend on the time zone of the machine running the tool.
  "SELECT o.id                                    AS order_id,
          o.status,
          (o.ordered_at AT TIME ZONE 'UTC')::date AS order_date,
          c.name                                  AS customer,
          c.country,
          p.name                                  AS product,
          p.category,
          oi.quantity,
          oi.unit_price
     FROM order_items oi
     JOIN orders    o ON o.id = oi.order_id
     JOIN customers c ON c.id = o.customer_id
     JOIN products  p ON p.id = oi.product_id
    ORDER BY o.id, p.id")

(defn- ->order-line
  "Turns a raw row into the shape the rest of the code uses:
  status as a keyword, date as a java.time.LocalDate."
  [row]
  (-> row
      (update :status keyword)
      (update :order-date #(.toLocalDate ^java.sql.Date %))))

(defn fetch-order-lines
  "Returns every order line as a vector of maps, e.g.
  {:order-id 1, :status :paid, :order-date <LocalDate 2026-06-19>,
   :customer \"Yousef Saleh\", :country \"Saudi Arabia\",
   :product \"USB-C Hub\", :category \"Electronics\",
   :quantity 2, :unit-price 39.50M}"
  [ds]
  (mapv ->order-line
        (jdbc/execute! ds [order-lines-sql]
                       {:builder-fn rs/as-unqualified-kebab-maps})))
