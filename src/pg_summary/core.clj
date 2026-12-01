(ns pg-summary.core
  "Entry point for the pg-summary command-line tool.")

(defn -main
  "Called by `clojure -M:run`. Command-line arguments arrive as strings."
  [& args]
  (println "pg-summary running on Clojure" (clojure-version))
  (when (seq args)
    (println "args:" (vec args))))