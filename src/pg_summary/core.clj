(ns pg-summary.core
  "Command-line entry point: parses options, reads the data, prints the report."
  (:require [clojure.string :as str]
            [clojure.tools.cli :as cli]
            [pg-summary.db :as db]
            [pg-summary.report :as report]
            [pg-summary.summary :as summary]))

(def cli-options
  [["-t" "--top N" "How many customers and products to rank"
    :default 5
    :parse-fn parse-long
    :validate [#(and % (pos? %)) "Must be a positive whole number"]]
   ["-h" "--help" "Show this help"]])

(defn- usage
  [options-summary]
  (str/join \newline
            ["Summarizes orders and revenue in the demo shop database."
             ""
             "Usage: clojure -M:run [options]"
             ""
             "Options:"
             options-summary
             ""
             "Connection settings come from PGHOST, PGPORT, PGDATABASE, PGUSER and PGPASSWORD."
             "Defaults match docker-compose.yml: demo@localhost:5433/shop."]))

(defn parse-args
  "Returns {:options {...}} to run the report, or {:exit-code n :message \"...\"}
  when the tool should only print a message (help or invalid options)."
  [args]
  (let [{:keys [options errors summary]} (cli/parse-opts args cli-options)]
    (cond
      (:help options) {:exit-code 0 :message (usage summary)}
      errors          {:exit-code 1 :message (str/join \newline (concat errors ["" (usage summary)]))}
      :else           {:options options})))

(defn- print-err
  [message]
  (binding [*out* *err*]
    (println message)))

(defn run
  "Does everything -main does but returns the exit code instead of exiting,
  so it is safe to call from the REPL."
  [args]
  (let [{:keys [options exit-code message]} (parse-args args)]
    (if exit-code
      (do (if (zero? exit-code) (println message) (print-err message))
          exit-code)
      (let [spec (db/db-spec (into {} (System/getenv)))]
        (try
          (-> (db/fetch-order-lines (db/datasource spec))
              (summary/summarize options)
              report/render
              println)
          0
          (catch java.sql.SQLException e
            (print-err (str "Could not read from Postgres at "
                            (:host spec) ":" (:port spec) "/" (:dbname spec) ": " (ex-message e)
                            "\nIs the database running? Try: docker compose up -d --wait"))
            2))))))

(defn -main
  [& args]
  (System/exit (run args)))
