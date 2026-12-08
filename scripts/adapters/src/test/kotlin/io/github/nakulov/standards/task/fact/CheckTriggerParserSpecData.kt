package io.github.nakulov.standards.task.fact

const val PARSER_CHECK_JOB = "jobs:\n  check:\n    runs-on: ubuntu-latest\n"
const val PARSER_QUOTED_BRANCHES = "on:\n  pull_request:\n    branches: [\"dev\", 'long/**'] # блоки long-плана\n" +
    PARSER_CHECK_JOB
const val PARSER_EVENT = "on: pull_request\n$PARSER_CHECK_JOB"
const val PARSER_EVENT_LIST = "on: [push, pull_request]\n$PARSER_CHECK_JOB"
const val PARSER_NO_SETTINGS = "on:\n  pull_request:\n  push:\n    branches: [dev]\n$PARSER_CHECK_JOB"
const val PARSER_TARGET_IGNORE = "on:\n  pull_request_target:\n    branches-ignore: dev\n$PARSER_CHECK_JOB"
const val PARSER_BOTH_EVENTS = "on:\n  pull_request:\n    branches: [dev]\n  pull_request_target:\n" +
    "    branches-ignore: [dev]\n$PARSER_CHECK_JOB"
const val PARSER_BRANCHES_STRING = "on:\n  pull_request:\n    branches: dev\n$PARSER_CHECK_JOB"
const val PARSER_ON_WITHOUT_VALUE = "on:\n$PARSER_CHECK_JOB"
const val PARSER_ON_NESTED_LIST = "on: [[push]]\n$PARSER_CHECK_JOB"
const val PARSER_BRANCHES_WITHOUT_VALUE = "on:\n  pull_request:\n    branches:\n$PARSER_CHECK_JOB"
const val PARSER_PUSH_ONLY = "on: push\n$PARSER_CHECK_JOB"
const val PARSER_TYPES_ONLY = "on:\n  pull_request:\n    types: [opened]\n$PARSER_CHECK_JOB"
const val PARSER_WITHOUT_ON = PARSER_CHECK_JOB
const val PARSER_NAMED_CHECK = "on: pull_request\njobs:\n  build:\n    name: check\n    runs-on: ubuntu-latest\n"
const val PARSER_RENAMED_CHECK = "on: pull_request\njobs:\n  check:\n    name: Build\n    runs-on: ubuntu-latest\n"
const val PARSER_WITHOUT_CHECK = "on: pull_request\njobs:\n  build:\n    runs-on: ubuntu-latest\n"
const val PARSER_WITHOUT_JOBS = "on: pull_request\n"
const val PARSER_UNCLOSED_LIST = "on: [push\n$PARSER_CHECK_JOB"
const val PARSER_LIST_ROOT = "- on\n- jobs\n"
const val PARSER_JOBS_LIST = "on: pull_request\njobs: [check]\n"
