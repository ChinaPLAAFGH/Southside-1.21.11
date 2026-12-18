dependencies {
    api(project(":codexus:cipher"))
    api(project(":codexus:development-sdk"))
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("org.tukaani:xz:1.10")
    implementation("net.java.dev.jna:jna-platform:5.17.0")
}
