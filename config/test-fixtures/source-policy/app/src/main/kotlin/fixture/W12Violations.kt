package fixture

class W12Violations : android.app.Activity() {
    fun readExtras() {
        intent.getStringExtra("url")
        val all = intent.extras
    }

    fun writeLogs() {
        getExternalFilesDir(null)
        val cache = externalCacheDir
    }
}
