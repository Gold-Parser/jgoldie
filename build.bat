::mvn package -DskipTests
::mvn test -Dmaven.test.failure.ignore=true | grep -E "FAILURE|ERROR|\[ERROR\]"

mvn package -Dmaven.test.failure.ignore=true