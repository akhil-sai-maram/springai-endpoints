plugins {
	java
	id("org.springframework.boot") version "4.2.1"
	id("io.spring.dependency-management") version "1.1.7"
}

group = "portfolio-ai"
version = "0.0.1-SNAPSHOT"

java {
	toolchain {
		languageVersion = JavaLanguageVersion.of(25)
	}
}

repositories {
	mavenCentral()
}

dependencies {
	implementation(platform("org.springframework.ai:spring-ai-bom:2.1.0"))
	implementation("org.springframework.boot:spring-boot-starter-webmvc")
	implementation("org.springframework.boot:spring-boot-starter-restclient")
	implementation("org.springframework.ai:spring-ai-starter-model-google-genai")
	implementation("org.apache.pdfbox:pdfbox:3.0.7")
	implementation("org.springframework.boot:spring-boot-starter-validation")
	implementation("com.bucket4j:bucket4j_jdk17-core:8.24.0")
	implementation("org.springframework.ai:spring-ai-session")
	implementation("org.springframework.ai:spring-ai-session-advisor")
	testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> {
	useJUnitPlatform()
}
