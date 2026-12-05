package fixture

class TestOnlyAllowed {
    fun waitInTest() {
        runBlocking { }
        Thread.sleep(1)
        GlobalScope.launch { }
    }
}
