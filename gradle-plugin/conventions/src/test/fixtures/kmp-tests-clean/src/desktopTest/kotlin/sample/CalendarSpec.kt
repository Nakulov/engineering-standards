package sample

class CalendarSpec : BehaviorSpec({
    check(makeJanuaryNames() != makeMondayNames())
})
