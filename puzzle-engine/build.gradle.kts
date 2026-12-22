plugins { kotlin("multiplatform") }
kotlin {
    jvm { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
    js { nodejs() }
    sourceSets { commonTest.dependencies { implementation(kotlin("test")) } }
}
tasks.withType<JavaCompile>().configureEach { sourceCompatibility = "17"; targetCompatibility = "17" }
tasks.withType<AbstractTestTask>().configureEach { outputs.upToDateWhen { false }; outputs.cacheIf { false }; testLogging { showStandardStreams = true } }
