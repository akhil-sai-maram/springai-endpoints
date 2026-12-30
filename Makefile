# Custom SAM build for SkillsChatbotFunction: bypasses SAM's default Java
# build (which expects a Java handler class, not a shell-script entrypoint).
# Builds the Spring Boot fat jar with Gradle and assembles the zip-package
# layout the AWS Lambda Web Adapter expects: app.jar + run.sh at the root.
#
# $(ARTIFACTS_DIR) is provided by `sam build`.
build-SkillsChatbotFunction:
	./gradlew bootJar
	cp build/libs/*.jar $(ARTIFACTS_DIR)/app.jar
	cp run.sh $(ARTIFACTS_DIR)/run.sh
	chmod +x $(ARTIFACTS_DIR)/run.sh
