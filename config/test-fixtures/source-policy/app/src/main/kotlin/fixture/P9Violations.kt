package fixture

import android.util.Log

class P9Violations : android.app.Activity() {
    fun bridge(view: Any) {
        view.javaClass.getDeclaredMethod("addJavascriptInterface")
        view.addJavascriptInterface(Any(), "bridge")
        view.pauseTimers()
    }

    fun key(code: Int) = code == android.view.KeyEvent.KEYCODE_BACK

    override fun onBackPressed() {
        GlobalScope.launch { }
        runBlocking { }
        Thread.sleep(1)
        Log.d("fixture", "log")
    }
}
