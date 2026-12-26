dependencies {
    api(project(":foundry-api"))
    implementation(project(":foundry-common"))
    implementation(project(":foundry-storage"))
    implementation(project(":foundry-machine"))
    testImplementation(project(":foundry-energy"))
    testImplementation(project(":foundry-fluid"))
    compileOnly("io.papermc.paper:paper-api:1.21-R0.1-SNAPSHOT")
    testImplementation("io.papermc.paper:paper-api:1.21-R0.1-SNAPSHOT")
}
