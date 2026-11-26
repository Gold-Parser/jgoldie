# Building Pebble and running tests without Maven (restricted environments)

Use this when Maven Central (`repo.maven.apache.org`) and `codeload.github.com` are blocked, but `git clone` from GitHub and `apt` work.

## 1. Prerequisites

```sh
apt-get update -qq
apt-get install -y -qq junit5 libslf4j-java libunbescape-java   # JUnit console launcher + deps
java -version                                                    # JDK 17+ (project targets 21)
```

## 2. Build Pebble and its two dependencies from source

Use `git clone` (tarball downloads may return 403).

```sh
mkdir -p /tmp/peb && cd /tmp/peb
export GIT_LFS_SKIP_SMUDGE=1
git clone -q --depth 1 --branch 4.1.3 https://github.com/PebbleTemplates/pebble pebble-4.1.3
git clone -q --depth 1 --branch unbescape-1.1.7.RELEASE https://github.com/unbescape/unbescape unb
git clone -q --depth 1 --branch v_2.0.20 https://github.com/qos-ch/slf4j slf

J="java -m jdk.compiler/com.sun.tools.javac.Main"
mkdir -p out/slf out/unb out/peb
$J -nowarn -source 8 -target 8 -d out/slf $(find slf/slf4j-api/src/main/java -name '*.java')
$J -nowarn -source 8 -target 8 -d out/unb $(find unb/src/main/java -name '*.java')
cp -r unb/src/main/resources/* out/unb/ 2>/dev/null
# Caffeine (optional cache) and Servlet integration are not needed, so they are skipped
SRC=$(find pebble-4.1.3/pebble/src/main/java -name '*.java' | grep -v -E "Caffeine|Servlet")
$J -nowarn -source 8 -target 8 -cp out/slf:out/unb -d out/peb $SRC
cp -r pebble-4.1.3/pebble/src/main/resources/* out/peb/ 2>/dev/null
```

Result: class directories in `/tmp/peb/out/{slf,unb,peb}`.

## 3. Compile the project and run the tests

Run from the project root (`/home/claude/goldie`).

```sh
CP=/tmp/peb/out/slf:/tmp/peb/out/unb:/tmp/peb/out/peb
JU=/usr/share/java/junit-jupiter-api.jar:/usr/share/java/junit-jupiter-params.jar:/usr/share/java/junit-platform-commons.jar:/usr/share/java/apiguardian-api.jar:/usr/share/java/opentest4j.jar
J="java -m jdk.compiler/com.sun.tools.javac.Main"
mkdir -p /tmp/pout/main /tmp/pout/test

$J -encoding UTF-8 -cp $CP -d /tmp/pout/main $(find src/main/java -name '*.java')
cp -r src/main/resources/. /tmp/pout/main/ 2>/dev/null
$J -encoding UTF-8 -cp $CP:/tmp/pout/main:$JU -d /tmp/pout/test $(find src/test/java -name '*.java')
cp -r src/test/resources/. /tmp/pout/test/ 2>/dev/null

java -jar /usr/share/java/junit-platform-console-standalone.jar \
  -cp $CP:/tmp/pout/main:/tmp/pout/test \
  --scan-classpath /tmp/pout/test --disable-banner --details=summary
```

Expected: `930 tests successful, 0 failed`. The "No SLF4J providers" warning is harmless.

## Notes

- This bypasses the `pom.xml`: it uses apt's JUnit (5.10.1, not the pinned 5.10.2) and skips packaging and the dependency plugin.
- With Maven Central access, run `mvn test` instead.
- Pebble is built with `-source 8 -target 8` to match its Java 8+ baseline; the project itself compiles at its default level.
