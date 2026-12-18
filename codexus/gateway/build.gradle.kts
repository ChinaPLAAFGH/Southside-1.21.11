plugins { application }

dependencies {
    implementation(project(":codexus:cipher"))
    implementation(project(":codexus:development-sdk"))
    implementation(project(":codexus:interceptors"))
    implementation(project(":codexus:game-launcher"))
    implementation("io.netty:netty-codec-http:4.2.7.Final")
}

application {
    mainClass.set("codexus.gateway.Gateway")
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}



// Development launches and distributions use the same fixed resources/static layout.
val prepareGatewayWebsite = tasks.register<Copy>("prepareGatewayWebsite") {
    from("src/main/dist/resources/static")
    into(layout.buildDirectory.dir("run/resources/static"))
}
tasks.named<JavaExec>("run") {
    dependsOn(prepareGatewayWebsite)
    workingDir(layout.buildDirectory.dir("run").get().asFile)
}



// The fixed data layout is relative to the distribution, including double-clicking bin/gateway.bat.
tasks.startScripts {
    doLast {
        val marker = "for %%i in (\"%APP_HOME%\") do set APP_HOME=%%~fi"
        windowsScript.writeText(windowsScript.readText().replace(marker, marker + "\r\ncd /d \"%APP_HOME%\"\r\nif errorlevel 1 exit /b 1"))
        unixScript.writeText(unixScript.readText().replace("CLASSPATH=", "cd \"${'$'}APP_HOME\" || exit 1\n\nCLASSPATH="))
    }
}
// Bundled plugins stay outside Gateway and are discovered by the SDK loader.
val bundledJavaPlugins = listOf(":codexus:plugin-base1206", ":codexus:plugin-heypixel")
distributions.main {
    contents {
        bundledJavaPlugins.forEach { from(project(it).tasks.named("jar")) { into("plugins") } }
    }
}
val prepareGatewayPlugins = tasks.register<Copy>("prepareGatewayPlugins") {
    bundledJavaPlugins.forEach { from(project(it).tasks.named("jar")) }
    into(layout.buildDirectory.dir("run/plugins"))
}
tasks.named<JavaExec>("run") { dependsOn(prepareGatewayPlugins) }
