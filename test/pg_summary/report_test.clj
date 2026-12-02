(ns pg-summary.report-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [pg-summary.report :as report]
            [pg-summary.summary :as s]))

(deftest money-test
  (is (= "1,234,567.50" (report/money 1234567.5M)))
  (is (= "0.00" (report/money 0M)))
  (is (= "-" (report/money nil))))

(deftest render-test
  (let [text (report/render
              (s/summarize [{:order-id 1 :status :paid :order-date (java.time.LocalDate/parse "2026-01-10")
                             :customer "Ana" :country "Lebanon" :product "Book" :category "Books"
                             :quantity 2 :unit-price 1500.00M}]
                           {}))]
    (testing "header shows the period"
      (is (str/starts-with? text "Shop summary: 2026-01-10 to 2026-01-10")))
    (testing "amounts are formatted with separators"
      (is (str/includes? text "3,000.00")))
    (testing "every section is present"
      (doseq [title ["Orders: 1" "Revenue (paid + shipped)" "Revenue by category"
                     "Revenue by month" "Top customers" "Top products"]]
        (is (str/includes? text title) title)))))

(deftest render-empty-test
  (is (str/includes? (report/render (s/summarize [] {})) "(none)")))
