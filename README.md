# pg-summary

A small Clojure command-line tool that reads orders from a PostgreSQL database
with [next.jdbc](https://github.com/seancorfield/next-jdbc) and prints a summary
of orders and revenue.

```
$ clojure -M:run --top 3
Shop summary: 2026-01-01 to 2026-06-29

Orders: 200
  paid                           83
  shipped                        54
  pending                        32
  cancelled                      31

Revenue (paid + shipped)
  total                   26,311.66
  average order              192.06

Revenue by category
  Sports                   8,996.50
  Electronics              8,634.46
  Home                     5,104.70
  Books                    3,576.00

Revenue by month
  2026-01                  3,974.58
  ...
  2026-06                  6,018.04

Top customers
  Tarek Daher              5,005.93
  Sara Mansour             3,685.73
  Lina Haddad              3,655.89

Top products
  Running Shoes            7,480.00
  Mechanical Keyboard      5,073.00
  Coffee Grinder           3,520.00
```

## Quick start

Requirements: Java 11+, the [Clojure CLI](https://clojure.org/guides/install_clojure), and Docker.

```bash
docker compose up -d --wait   # Postgres 16 on port 5433, created and seeded on first start
clojure -M:run                # print the summary
clojure -M:run --top 3        # rank only the top 3 customers and products
clojure -M:run --help
```

`docker compose down -v` deletes the database; the next `up` seeds it again.

### Options and settings

| Option | Default | |
|---|---|---|
| `-t`, `--top N` | 5 | How many customers and products to rank |
| `-h`, `--help` | | Show usage |

The connection comes from the standard Postgres variables `PGHOST`, `PGPORT`,
`PGDATABASE`, `PGUSER` and `PGPASSWORD`. Without them the tool uses the Docker
database (`demo@localhost:5433/shop`).

Exit codes: `0` success, `1` invalid options, `2` the database could not be read.

## Tests

```bash
clojure -X:test                              # all tests (needs the Docker database)
clojure -X:test :excludes '[:integration]'   # only tests that need no database
```

The unit tests use small hand-made data whose totals can be checked by hand.
The integration test reads the seeded database and checks exact totals, which
works because the seed data is the same on every run.

## Design

```
Postgres ──► db.clj ──► summary.clj ──► report.clj ──► core.clj ──► stdout
            (rows to    (pure: maps     (pure: map    (options,
             maps)       to summary)     to text)      wiring, exit codes)
```

| Namespace | Responsibility | Side effects |
|---|---|---|
| `pg-summary.db` | Connection settings, the order-lines query, shaping rows into maps | Reads the database |
| `pg-summary.summary` | Revenue, order counts, groupings and rankings | None |
| `pg-summary.report` | Formats the summary as aligned text | None |
| `pg-summary.core` | Parses options, connects the parts, maps errors to exit codes | Prints, exits |

Decisions worth noting:

- **Pure core, side effects at the edges.** Only `db` and `core` touch the outside
  world. `summary` and `report` take data and return data, so they are tested
  without a database or mocks, and are easy to try in the REPL.
- **One generic grouping function.** `revenue-by` takes any key function, so
  `(revenue-by :category lines)`, `(revenue-by :customer lines)` and
  `(revenue-by month-of lines)` share one implementation.
- **Aggregation in Clojure, not SQL.** The query returns one row per order line
  and Clojure does the grouping. That keeps the logic in testable functions and is
  fine for this data size; for large tables the grouping would move into SQL.
- **Money as `BigDecimal`.** Postgres `NUMERIC` arrives as `BigDecimal`, sums stay
  exact, and the average is divided with an explicit scale and rounding mode
  (`HALF_UP`, 2 decimals).
- **Revenue counts only paid and shipped orders.** Pending orders are not paid yet
  and cancelled ones never will be. The set lives in `summary/revenue-statuses`.
- **Results don't depend on the machine.** Dates are taken in UTC in the query,
  and numbers are formatted with a fixed locale.
- **`run` vs `-main`.** `run` does the work and returns an exit code; `-main` only
  calls `System/exit` with it. `run` and `parse-args` can be called from the REPL
  and tests without ending the JVM.
- **Reproducible database.** `docker-compose.yml` seeds the same data on every fresh
  start, and its healthcheck uses TCP, so `--wait` returns only after seeding has
  finished (during seeding Postgres listens on a local socket only).

## Working in the REPL

Start a REPL with your editor (e.g. Calva's jack-in, with the `:test` alias for tests), then:

```clojure
(require '[pg-summary.db :as db] '[pg-summary.summary :as s] '[pg-summary.core :as core])

(def lines (db/fetch-order-lines (db/datasource (db/db-spec {}))))
(s/summarize lines {:top 3})
(s/revenue-by :country (s/sales lines))   ; a grouping that isn't in the report
(core/run ["--top" "3"])                  ; the whole tool, without exiting the JVM
```

## Project layout

```
deps.edn                 dependencies and the :run / :test aliases
docker-compose.yml       Postgres 16 on port 5433
db/init/01-schema.sql    customers, products, orders, order_items
db/init/02-seed.sql      deterministic sample data (200 orders)
src/pg_summary/          db, summary, report, core
test/pg_summary/         one test namespace per source namespace
```
