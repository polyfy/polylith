(ns se.external.test-run-id-demo
  "A minimal in-process test runner that shows how the :test-run-id can be used
   to share state between all the test runner instances of a test run.

   The poly tool creates one instance of each test runner per project, so a test
   runner normally only knows about 'its' project. The :test-run-id is the same for
   all projects during one execution of the test command, and changes for each new
   execution. That makes it possible to initialise something once per test run,
   such as the random seed below, and reuse it in every project."
  (:require [polylith.clj.core.test-runner-contract.interface :as test-runner-contract]))

;; Lives in the poly tool's own classloader, and is therefore shared by all
;; instances of this test runner (and survives between test runs in a poly shell).
(defonce state (atom nil))

(defn shared-state!
  "Returns the state that is shared by the given test run.
   A new seed is created the first time we see a test-run-id."
  [test-run-id]
  (swap! state (fn [{current-id :test-run-id :as current}]
                 (if (= current-id test-run-id)
                   (update current :project-count inc)
                   {:test-run-id test-run-id
                    :seed (rand-int Integer/MAX_VALUE)
                    :project-count 1}))))

(defn create [{:keys [project test-run-id]}]
  (reify test-runner-contract/TestRunner
    (test-runner-name [_] "Test run id demo")

    (test-sources-present? [_] true)

    (tests-present? [_ _runner-opts] true)

    (run-tests [_ {:keys [is-verbose]}]
      (let [{:keys [seed project-count]} (shared-state! test-run-id)]
        (println (str "Project " project-count " in this test run (" (:name project) ") "
                      (if (= 1 project-count)
                        "created a new seed."
                        "reuses the seed created by the first project.")))
        (when is-verbose
          (println (str "# test-run-id: " test-run-id ", seed: " seed)))))))
