./mvnw -q clean install -DskipTests

./mvnw -pl tms-api spring-boot:run

./mvnw -q -pl tms-domain compile

./mvnw -q -pl tms-api compile

./mvnw clean install

./mvnw -pl tms-api spring-boot:run

git push -u origin feature/your-branch-name
