(ns pg-summary.db-test
  (:require [clojure.test :refer [deftest is testing]]
            [next.jdbc :as jdbc]
            [pg-summary.db :as db]
            [pg-summary.summary :as s])
  (:import (java.time LocalDate)))

(deftest db-spec-test
  (testing "defaults match docker-compose.yml"
    (is (= {:dbtype "postgresql" :host "localhost" :port 5433
            :dbname "shop" :user "demo" :password "demo"}
           (db/db-spec {}))))
  (testing "environment variables override the defaults"
    (is (= {:dbtype "postgresql" :host "db.internal" :port 6543
            :dbname "shop" :user "demo" :password "secret"}
           (db/db-spec {"PGHOST" "db.internal" "PGPORT" "6543" "PGPASSWORD" "secret"})))))

;; Integration test: reads the seeded Docker database. The seed is
;; deterministic, so exact totals can be checked.
;; Skip it with: clojure -X:test :excludes '[:integration]'

(def ^:private ds (db/datasource (db/db-spec (into {} (System/getenv)))))

(defn- db-reachable?
  []
  (try
    (jdbc/execute-one! ds ["SELECT 1"])
    true
    (catch java.sql.SQLException _ false)))

(deftest ^:integration seeded-database-test
  (if-not (db-reachable?)
    (is false "Demo database not reachable. Start it with: docker compose up -d --wait")
    (let [lines   (db/fetch-order-lines ds)
          summary (s/summarize lines {:top 1})]
      (testing "order lines have the expected shape"
        (is (= 401 (count lines)))
        (is (= {:order-id 1 :status :paid :order-date (LocalDate/parse "2026-06-19")
                :customer "Yousef Saleh" :country "Saudi Arabia"
                :product "USB-C Hub" :category "Electronics"
                :quantity 2 :unit-price 39.50M}
               (first lines))))
      (testing "summary matches the seed data"
        (is (= {:total 200 :by-status {:paid 83 :shipped 54 :pending 32 :cancelled 31}}
               (:orders summary)))
        (is (= 26311.66M (get-in summary [:revenue :total])))
        (is (= 192.06M (get-in summary [:revenue :average-order])))
        (is (= [["Tarek Daher" 5005.93M]] (get-in summary [:revenue :top-customers])))))))
