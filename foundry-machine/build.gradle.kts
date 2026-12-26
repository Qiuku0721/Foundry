dependencies {
    api(project(":foundry-api"))
    implementation(project(":foundry-common"))
    implementation(project(":foundry-energy"))
    implementation(project(":foundry-fluid"))
    implementation(project(":foundry-recipe"))
    compileOnly("io.papermc.paper:paper-api:1.21-R0.1-SNAPSHOT")
}
