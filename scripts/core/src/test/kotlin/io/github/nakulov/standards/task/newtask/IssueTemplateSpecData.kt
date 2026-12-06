package io.github.nakulov.standards.task.newtask

const val TASK_TEMPLATE_TEXT = "---\nname: Задача\nlabels: [type:task]\n---\nтекст"
const val TWO_LABELS_TEMPLATE_TEXT = "---\nname: Задача\nlabels: [process, type:task]\n---\nтекст"
const val FOREIGN_LABEL_TEMPLATE_TEXT = "---\nname: Задача\nlabels: [process]\n---\n"
const val LATE_LABEL_TEMPLATE_TEXT = "---\nname: Задача\n---\nlabels: [type:task]\n"
const val NO_HEADER_TEMPLATE_TEXT = "name: Задача\nlabels: [type:task]\n"
const val TASK_LABEL = "type:task"
