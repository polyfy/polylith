(ns polylith.clj.core.test-runner-orchestrator.core-test
  (:require [clojure.test :refer :all]
            [polylith.clj.core.test-runner-orchestrator.core :as core])
  (:import (clojure.lang ExceptionInfo)))

(defn ->mock-execute-fn [& {:keys [returns?] :or {returns? true}}]
  (let [mock-state (atom {:call-args  []
                          :call-count 0})
        mock-fn (fn [& args]
                  (swap! mock-state
                         #(-> %
                              (update :call-args conj (vec args))
                              (update :call-count inc)))
                  returns?)]
    {:mock-fn mock-fn
     :mock    mock-state}))

(deftest execute-setup-fn--external-test-runner--do-nothing-and-return-true
  (let [{:keys [mock-fn mock]} (->mock-execute-fn)
        setup-fn (fn [_project-name])]
    (with-redefs [core/execute-fn mock-fn]
      (let [result (core/execute-setup-fn {:name "test-project-name"} "light"
                                          {:setup-fn   setup-fn
                                           :process-ns 'test-process-ns})]
        (is (true? result))
        (is (zero? (:call-count @mock)))))))

(deftest execute-setup-fn--in-process-test-runner-and-no-setup-fn--do-nothing-and-return-true
  (let [{:keys [mock-fn mock]} (->mock-execute-fn)
        class-loader "test-class-loader"]
    (with-redefs [core/execute-fn mock-fn]
      (let [result (core/execute-setup-fn {:name "test-project-name"} "light"
                                          {:class-loader class-loader})]
        (is (true? result))
        (is (zero? (:call-count @mock)))))))

(deftest execute-setup-fn--in-process-test-runner-and-with-setup-fn--execute-setup-fn
  (let [{:keys [mock-fn mock]} (->mock-execute-fn)
        setup-fn (fn [_project-name])
        class-loader "test-class-loader"]
    (with-redefs [core/execute-fn mock-fn]
      (let [result (core/execute-setup-fn {:name "test-project-name"} "light"
                                          {:setup-fn     setup-fn
                                           :class-loader class-loader})]
        (is (true? result))
        (is (= 1
               (:call-count @mock)))
        (is (= [[setup-fn "setup" "test-project-name" class-loader "light"]]
               (:call-args @mock)))))))

(deftest execute-setup-fn--in-process-test-runner-and-with-setup-fn-returns-false--execute-setup-fn
  (let [{:keys [mock-fn mock]} (->mock-execute-fn :returns? false)
        setup-fn (fn [_project-name])
        class-loader "test-class-loader"]
    (with-redefs [core/execute-fn mock-fn]
      (let [result (core/execute-setup-fn {:name "test-project-name"} "light"
                                          {:setup-fn     setup-fn
                                           :class-loader class-loader})]
        (is (false? result))
        (is (= 1
               (:call-count @mock)))
        (is (= [[setup-fn "setup" "test-project-name" class-loader "light"]]
               (:call-args @mock)))))))

(deftest execute-teardown-fn--external-test-runner--do-nothing-and-return-nil
  (let [{:keys [mock-fn mock]} (->mock-execute-fn)
        teardown-fn (fn [_project-name])]
    (with-redefs [core/execute-fn mock-fn]
      (let [result (core/execute-teardown-fn {:name "test-project-name"} "light"
                                             {:teardown-fn teardown-fn
                                              :process-ns  'test-process-ns}
                                             true)]
        (is (nil? result))
        (is (zero? (:call-count @mock)))))))

(deftest execute-teardown-fn--in-process-test-runner-and-no-teardown-fn--do-nothing-and-return-nil
  (let [{:keys [mock-fn mock]} (->mock-execute-fn)
        class-loader "test-class-loader"]
    (with-redefs [core/execute-fn mock-fn]
      (let [result (core/execute-teardown-fn {:name "test-project-name"} "light"
                                             {:class-loader class-loader}
                                             false)]
        (is (nil? result))
        (is (zero? (:call-count @mock)))))))

(deftest execute-teardown-fn--in-process-test-runner-and-with-teardown-fn-and-teardown-success--execute-teardown-and-return-nil
  (let [{:keys [mock-fn mock]} (->mock-execute-fn)
        teardown-fn (fn [_project-name])
        class-loader "test-class-loader"]
    (with-redefs [core/execute-fn mock-fn]
      (let [result (core/execute-teardown-fn {:name "test-project-name"} "light"
                                             {:teardown-fn  teardown-fn
                                              :class-loader class-loader}
                                             true)]
        (is (nil? result))
        (is (= 1
               (:call-count @mock)))
        (is (= [[teardown-fn "teardown" "test-project-name" class-loader "light"]]
               (:call-args @mock)))))))

(deftest execute-teardown-fn--in-process-test-runner-and-with-teardown-fn-and-teardown-fail-and-throws--execute-teardown-and-throw
  (let [{:keys [mock-fn mock]} (->mock-execute-fn :returns? false)
        teardown-fn (fn [_project-name])
        class-loader "test-class-loader"]
    (with-redefs [core/execute-fn mock-fn]
      (try
        (core/execute-teardown-fn {:name "test-project-name"} "light"
                                  {:teardown-fn  teardown-fn
                                   :class-loader class-loader}
                                  true)
        (catch ExceptionInfo e
          (is (= (ex-data e)
                 {:project          {:name "test-project-name"}
                  :teardown-failed? true}))))
      (is (= 1
             (:call-count @mock)))
      (is (= [[teardown-fn "teardown" "test-project-name" class-loader "light"]]
             (:call-args @mock))))))

(deftest execute-teardown-fn--in-process-test-runner-and-with-teardown-fn-and-teardown-fail-and-not-throws--execute-teardown-and-return-nil
  (let [{:keys [mock-fn mock]} (->mock-execute-fn :returns? false)
        teardown-fn (fn [_project-name])
        class-loader "test-class-loader"]
    (with-redefs [core/execute-fn mock-fn]
      (let [result (core/execute-teardown-fn {:name "test-project-name"} "light"
                                             {:teardown-fn  teardown-fn
                                              :class-loader class-loader}
                                             false)]
        (is (nil? result))
        (is (= 1
               (:call-count @mock)))
        (is (= [[teardown-fn "teardown" "test-project-name" class-loader "light"]]
               (:call-args @mock)))))))

(deftest test-opts--includes-the-test-run-id
  (is (= {:workspace     {:name "ws"}
          :project       {:name "p1" :test {:create-test-runner [:default]}}
          :changes       {:changed-files []}
          :test-settings {:create-test-runner [:default]}
          :test-run-id   "my-test-run-id"
          :is-verbose    false
          :color-mode    "none"}
         (core/->test-opts {:name "ws"}
                           {:changed-files []}
                           {:name "p1" :test {:create-test-runner [:default]}}
                           "my-test-run-id"
                           false
                           "none"))))

(defn run-and-collect-test-run-ids
  "Executes the test run and returns [project-name test-run-id] for each tested project."
  [workspace]
  (let [calls (atom [])]
    (with-redefs [core/run-tests-for-project (fn [{:keys [project test-run-id]}]
                                               (swap! calls conj [(:name project) test-run-id]))]
      (with-out-str
        (core/run workspace false "none")))
    @calls))

(deftest run--all-projects-share-the-same-test-run-id-which-is-unique-per-test-run
  (let [workspace {:projects   [{:name "p2" :bricks-to-test ["b"]}
                                {:name "p1" :bricks-to-test ["a"]}
                                {:name "p3" :bricks-to-test [] :projects-to-test []}]
                   :user-input {}
                   :settings   {}}
        run1 (run-and-collect-test-run-ids workspace)
        run2 (run-and-collect-test-run-ids workspace)
        id1 (-> run1 first second)
        id2 (-> run2 first second)]
    (is (= ["p1" "p2"] (mapv first run1)))
    (is (string? id1))
    (is (some? (parse-uuid id1)))
    (is (= [id1 id1] (mapv second run1)))
    (is (= [id2 id2] (mapv second run2)))
    (is (not= id1 id2))))
