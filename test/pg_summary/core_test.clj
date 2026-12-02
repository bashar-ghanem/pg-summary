(ns pg-summary.core-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [pg-summary.core :as core]))

(deftest parse-args-test
  (testing "defaults"
    (is (= {:options {:top 5}} (core/parse-args []))))
  (testing "--top and its short form -t"
    (is (= {:options {:top 3}} (core/parse-args ["--top" "3"])))
    (is (= {:options {:top 3}} (core/parse-args ["-t" "3"]))))
  (testing "help exits with 0 and shows usage"
    (let [{:keys [exit-code message]} (core/parse-args ["--help"])]
      (is (= 0 exit-code))
      (is (str/includes? message "Usage: clojure -M:run"))))
  (testing "invalid values exit with 1 and explain why"
    (doseq [bad ["abc" "0" "-2"]]
      (let [{:keys [exit-code message]} (core/parse-args ["--top" bad])]
        (is (= 1 exit-code) bad)
        (is (str/includes? message "Must be a positive whole number") bad))))
  (testing "unknown options exit with 1"
    (is (= 1 (:exit-code (core/parse-args ["--nope"]))))))
