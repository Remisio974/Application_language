buildscript {
    repositories {
        google { content { includeGroupByRegex("com\\.android.*|androidx.*|com\\.google\\.android.*|com\\.google\\.testing.*") } }
        mavenCentral()
    }
    dependencies {
        classpath("com.android.tools.build:gradle:8.9.2")
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.1.20")
        classpath("org.jetbrains.kotlin:compose-compiler-gradle-plugin:2.1.20")
    }
}
