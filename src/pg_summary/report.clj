(ns pg-summary.report
  "Turns a summary map (see pg-summary.summary/summarize) into a text report.
  Pure: returns a string; printing happens in pg-summary.core."
  (:require [clojure.string :as str]
            [pg-summary.summary :as summary])
  (:import (java.util Locale)))

(defn- fmt
  "String/format with a fixed locale, so numbers look the same on every machine."
  [pattern & args]
  (String/format Locale/ROOT pattern (to-array args)))

(defn money
  "2-decimal amount with thousands separators, e.g. 26,311.66. \"-\" for nil."
  [amount]
  (if amount (fmt "%,.2f" amount) "-"))

(defn- label
  [x]
  (if (keyword? x) (name x) (str x)))

(defn- table
  "A title line followed by one line per [label value] pair, with labels
  padded to `width` so the values line up."
  [width {:keys [title pairs format-value]}]
  (cons title
        (if (seq pairs)
          (for [[k v] pairs]
            (fmt (str "  %-" width "s  %12s") (label k) (format-value v)))
          ["  (none)"])))

(defn render
  "The whole summary as a multi-line string."
  [{:keys [period orders revenue]}]
  (let [counted (str/join " + " (map name (sort summary/revenue-statuses)))
        tables  [{:title        (str "Orders: " (:total orders))
                  :pairs        (summary/ranked (:by-status orders))
                  :format-value str}
                 {:title        (str "Revenue (" counted ")")
                  :pairs        [["total" (:total revenue)]
                                 ["average order" (:average-order revenue)]]
                  :format-value money}
                 {:title "Revenue by category" :pairs (:by-category revenue)   :format-value money}
                 {:title "Revenue by month"    :pairs (:by-month revenue)      :format-value money}
                 {:title "Top customers"       :pairs (:top-customers revenue) :format-value money}
                 {:title "Top products"        :pairs (:top-products revenue)  :format-value money}]
        width   (apply max 1 (for [t tables, [k _] (:pairs t)] (count (label k))))]
    (str/join
     \newline
     (concat
      [(str "Shop summary: " (or (:from period) "-") " to " (or (:to period) "-"))
       ""]
      (->> tables
           (map #(table width %))
           (interpose [""])
           (apply concat))))))
