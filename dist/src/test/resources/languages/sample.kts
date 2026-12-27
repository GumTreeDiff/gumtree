plugins {
    kotlin("jvm") version "2.5.0"
}

val names = listOf("a", "b").map { it.uppercase() }

tasks.register("hello") {
    doLast { println("Hello ${names.joinToString()}") }
}
