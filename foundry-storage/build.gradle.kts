dependencies {
    api(project(":foundry-api"))
    compileOnly("io.papermc.paper:paper-api:1.21-R0.1-SNAPSHOT")

    // SQLite database
    implementation("org.xerial:sqlite-jdbc:3.46.1.3")
}
