package fixture

fun bad(view: Any) {
    view.evaluateJavascript("true", null)
}
