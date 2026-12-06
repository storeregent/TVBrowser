package fixture

class IntentInTestAllowed {
    fun buildIntent(intent: android.content.Intent) {
        intent.getStringExtra("argument")
        getExternalFilesDir(null)
    }
}
