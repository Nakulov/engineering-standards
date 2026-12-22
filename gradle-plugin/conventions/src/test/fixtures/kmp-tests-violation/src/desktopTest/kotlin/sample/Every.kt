package sample

// Вместо MockK: StubsInMockBlock узнаёт заглушку по имени вызова, библиотека образцу не нужна.
fun every(stubAction: () -> Unit) {
    stubAction()
}
