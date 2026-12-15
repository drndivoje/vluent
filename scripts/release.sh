#!/bin/bash

set -e

# Run from the repository root, wherever the script is called from
cd "$(dirname "$0")/.."

# Check if version argument is provided
if [ -z "$1" ]; then
    echo "Usage: ./release.sh <version>"
    echo "Example: ./release.sh 0.0.3"
    exit 1
fi

VERSION=$1
NEXT_VERSION="${VERSION%.*}.$((${VERSION##*.} + 1))-SNAPSHOT"

echo "=== Releasing version $VERSION ==="

# Set release version (the parent and all modules: vluent, vluent-spring-boot-starter)
echo "Setting version to $VERSION..."
./mvnw versions:set -DnewVersion="$VERSION"
./mvnw versions:commit

# Update the installation snippets in the README (Maven and Gradle, core and starter)
echo "Updating README versions to $VERSION..."
perl -0pi -e 's{(<artifactId>vluent(?:-spring-boot-starter)?</artifactId>\s*<version>)[^<]+(</version>)}{${1}'"$VERSION"'${2}}g; s{(io\.github\.drndivoje:vluent(?:-spring-boot-starter)?:)[^\x27"\s]+}{${1}'"$VERSION"'}g' README.md

# Format code
echo "Applying Spotless formatting..."
./mvnw spotless:apply

# Verify build. This also runs ReadmeExamplesTest and ReadmeSpringExamplesTest, which contain
# every code example of the README: a release fails if an example no longer compiles or behaves as
# documented.
echo "Verifying build..."
./mvnw clean verify -Pdeployment

# Deploy to Sonatype Central
echo "Deploying to Sonatype Central..."
./mvnw deploy -Pdeployment

# Git operations
echo "Committing and tagging..."
git add -A
git commit -m "Release $VERSION"
git tag "v$VERSION"
git push origin master --tags

# Prepare next snapshot
echo "Preparing next development version $NEXT_VERSION..."
./mvnw versions:set -DnewVersion="$NEXT_VERSION"
./mvnw versions:commit
git add pom.xml vluent/pom.xml vluent-spring-boot-starter/pom.xml
git commit -m "Prepare $NEXT_VERSION"
git push origin

echo "=== Release $VERSION completed successfully ==="
