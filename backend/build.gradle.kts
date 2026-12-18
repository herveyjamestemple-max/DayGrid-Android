plugins {
    kotlin("jvm")
    application
}

group = "com.daygrid.backend"
version = "2.0.0"

dependencies {
    implementation("org.jetbrains.kotlin:kotlin-stdlib")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.0")
    testImplementation("junit:junit:4.13.2")
}

application {
    mainClass.set("com.daygrid.backend.BackendKt")
}

