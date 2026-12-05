// Fail-first fixture for detekt (detektFailFirstProof). Every violation here is on purpose.
// It is never compiled and the real `detekt` task does not scan this directory.
import java.io.*

fun magicNumber(): Int {
    println("semicolon");
    return 4711
}

fun emptyFunction() {
}

fun useFile(): Boolean = File("x").exists()
