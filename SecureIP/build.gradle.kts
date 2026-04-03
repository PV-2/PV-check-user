plugins {
    id("java")
    id("io.github.goooler.shadow") version "8.1.8"
}

group = "com.example.secureip"
version = "1.1.1"

repositories {
    mavenCentral()
    maven {
        name = "papermc-repo"
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
    maven {
        name = "sonatype"
        url = uri("https://oss.sonatype.org/content/groups/public/")
    }
    maven { url = uri("https://m2.dv8tion.net/releases") }
    maven { url = uri("https://nexus.scarsz.me/content/groups/public/") } // DiscordSRV
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.20.4-R0.1-SNAPSHOT")
    compileOnly("com.discordsrv:discordsrv:1.27.0")
    compileOnly("net.luckperms:api:5.4")

    implementation("com.zaxxer:HikariCP:5.1.0")
    implementation("org.xerial:sqlite-jdbc:3.45.1.0")
    implementation("com.mysql:mysql-connector-j:8.3.0")
    implementation("org.postgresql:postgresql:42.7.2")
    
    // Using standalone JDA if DiscordSRV is disabled
    implementation("net.dv8tion:JDA:5.0.0-beta.20") {
        exclude(module = "opus-java")
    }

    // GeoIP MaxMind
    implementation("com.maxmind.geoip2:geoip2:4.2.0")
}

val targetJavaVersion = 17
java {
    val javaVersion = JavaVersion.toVersion(targetJavaVersion)
    if (JavaVersion.current() < javaVersion) {
        toolchain.languageVersion.set(JavaLanguageVersion.of(targetJavaVersion))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    if (targetJavaVersion >= 10 || JavaVersion.current().isJava10Compatible) {
        options.release.set(targetJavaVersion)
    }
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand(props)
    }
}

tasks.shadowJar {
    archiveClassifier.set("") // Overwrite default jar
    relocate("com.zaxxer.hikari", "com.example.secureip.libs.hikari")
    relocate("com.maxmind", "com.example.secureip.libs.maxmind")
    relocate("net.dv8tion.jda", "com.example.secureip.libs.jda")
    relocate("org.postgresql", "com.example.secureip.libs.postgresql")
    relocate("com.mysql", "com.example.secureip.libs.mysql")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

