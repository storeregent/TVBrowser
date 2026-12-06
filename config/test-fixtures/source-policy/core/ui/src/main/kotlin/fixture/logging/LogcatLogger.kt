package fixture.logging

import android.util.Log

class LogcatLogger {
    fun log(message: String) = Log.i("fixture", message)
}
