(ns pg-summary.summary
  "Pure functions that turn order lines (see pg-summary.db/fetch-order-lines)
  into a summary. No database and no printing here: data in, data out."
  (:import (java.math RoundingMode)
           (java.time YearMonth)))

(def revenue-statuses
  "Orders that count as revenue. Pending orders aren't paid yet,
  and cancelled orders never will be."
  #{:paid :shipped})

(defn line-total
  "Amount for one order line: quantity x unit price."
  [{:keys [quantity unit-price]}]
  (* quantity unit-price))

(defn sales
  "Only the lines whose order counts as revenue."
  [lines]
  (filter (comp revenue-statuses :status) lines))

(defn total-revenue
  [lines]
  (reduce + 0M (map line-total lines)))

(defn order-count
  "Number of distinct orders (an order has one line per product)."
  [lines]
  (count (distinct (map :order-id lines))))

(defn average-order-value
  "Revenue per order, rounded to cents. nil when there are no orders."
  [lines]
  (let [n (order-count lines)]
    (when (pos? n)
      (.divide ^BigDecimal (total-revenue lines) (bigdec n) 2 RoundingMode/HALF_UP))))

(defn orders-by-status
  "Number of orders (not lines) per status."
  [lines]
  (->> lines
       (map (juxt :order-id :status))
       distinct
       (map second)
       frequencies))

(defn revenue-by
  "Sums line totals grouped by (key-fn line). Returns a map of key -> revenue."
  [key-fn lines]
  (reduce (fn [totals line]
            (update totals (key-fn line) (fnil + 0M) (line-total line)))
          {}
          lines))

(defn ranked
  "Entries of map `m` as [key value] pairs, highest value first.
  Ties are ordered by key, so the output is always the same."
  [m]
  (vec (sort-by (juxt (comp - val) key) m)))

(defn month-of
  [line]
  (YearMonth/from (:order-date line)))

(defn summarize
  "Builds the whole summary from all order lines.
  Options: :top - how many customers and products to rank (default 5)."
  [lines {:keys [top] :or {top 5}}]
  (let [sold  (sales lines)
        dates (sort (map :order-date lines))]
    {:period  {:from (first dates)
               :to   (last dates)}
     :orders  {:total     (order-count lines)
               :by-status (orders-by-status lines)}
     :revenue {:total         (total-revenue sold)
               :average-order (average-order-value sold)
               :by-category   (ranked (revenue-by :category sold))
               :by-month      (into (sorted-map) (revenue-by month-of sold))
               :top-customers (vec (take top (ranked (revenue-by :customer sold))))
               :top-products  (vec (take top (ranked (revenue-by :product sold))))}}))
