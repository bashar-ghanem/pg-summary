(ns pg-summary.summary-test
  (:require [clojure.test :refer [deftest is testing]]
            [pg-summary.summary :as s])
  (:import (java.time LocalDate YearMonth)))

(defn- line
  [order-id status date customer product category quantity unit-price]
  {:order-id   order-id
   :status     status
   :order-date (LocalDate/parse date)
   :customer   customer
   :country    "Lebanon"
   :product    product
   :category   category
   :quantity   quantity
   :unit-price unit-price})

;; Four small orders whose numbers are easy to check by hand:
;;   order 1  paid       Ana  2 x Book 10.00 + 1 x Lamp 30.00 = 50.00
;;   order 2  shipped    Ben  1 x Book 10.00                  = 10.00
;;   order 3  pending    Ana  1 x Lamp 30.00   (not revenue)
;;   order 4  cancelled  Ben  3 x Lamp 30.00   (not revenue)
(def lines
  [(line 1 :paid      "2026-01-10" "Ana" "Book" "Books" 2 10.00M)
   (line 1 :paid      "2026-01-10" "Ana" "Lamp" "Home"  1 30.00M)
   (line 2 :shipped   "2026-02-05" "Ben" "Book" "Books" 1 10.00M)
   (line 3 :pending   "2026-02-20" "Ana" "Lamp" "Home"  1 30.00M)
   (line 4 :cancelled "2026-03-01" "Ben" "Lamp" "Home"  3 30.00M)])

(deftest line-total-test
  (is (= 20.00M (s/line-total {:quantity 2 :unit-price 10.00M}))))

(deftest sales-test
  (testing "only paid and shipped orders count as revenue"
    (is (= #{1 2} (set (map :order-id (s/sales lines)))))))

(deftest orders-test
  (testing "orders are counted once, not once per line"
    (is (= 4 (s/order-count lines)))
    (is (= {:paid 1 :shipped 1 :pending 1 :cancelled 1}
           (s/orders-by-status lines)))))

(deftest revenue-test
  (let [sold (s/sales lines)]
    (is (= 60.00M (s/total-revenue sold)))
    (is (= {"Books" 30.00M "Home" 30.00M} (s/revenue-by :category sold)))
    (is (= {(YearMonth/of 2026 1) 50.00M (YearMonth/of 2026 2) 10.00M}
           (s/revenue-by s/month-of sold)))))

(deftest average-order-value-test
  (is (= 30.00M (s/average-order-value (s/sales lines))))
  (testing "rounds half up to cents"
    ;; 0.05 over 2 orders = 0.025 -> 0.03
    (is (= 0.03M (s/average-order-value
                  [(line 1 :paid "2026-01-01" "Ana" "Pen" "Office" 1 0.05M)
                   (line 2 :paid "2026-01-01" "Ana" "Cap" "Office" 1 0.00M)]))))
  (testing "nil when there are no orders, instead of dividing by zero"
    (is (nil? (s/average-order-value [])))))

(deftest ranked-test
  (testing "highest first"
    (is (= [["b" 3] ["a" 1]] (s/ranked {"a" 1 "b" 3}))))
  (testing "ties are ordered by key, so the result is always the same"
    (is (= [["Books" 30.00M] ["Home" 30.00M]]
           (s/ranked {"Home" 30.00M "Books" 30.00M})))))

(deftest summarize-test
  (is (= {:period  {:from (LocalDate/parse "2026-01-10")
                    :to   (LocalDate/parse "2026-03-01")}
          :orders  {:total     4
                    :by-status {:paid 1 :shipped 1 :pending 1 :cancelled 1}}
          :revenue {:total         60.00M
                    :average-order 30.00M
                    :by-category   [["Books" 30.00M] ["Home" 30.00M]]
                    :by-month      {(YearMonth/of 2026 1) 50.00M
                                    (YearMonth/of 2026 2) 10.00M}
                    :top-customers [["Ana" 50.00M]]
                    :top-products  [["Book" 30.00M]]}}
         (s/summarize lines {:top 1})))
  (testing "empty input gives an empty summary, not an exception"
    (is (= 0 (get-in (s/summarize [] {}) [:orders :total])))))
