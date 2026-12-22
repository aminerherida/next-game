plugins { kotlin("jvm"); application }
dependencies { implementation(project(":puzzle-engine")) }
application { mainClass.set("PackKt") }
