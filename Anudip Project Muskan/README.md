# Typing Speed Tester (Java Swing + MySQL)

## Setup
1. Install MySQL and create database/table:
   - `mysql -u root -p < db_setup.sql`
2. Add MySQL JDBC driver jar to classpath (`mysql-connector-java-8.0.<x>.jar`).

## Compile
`javac -cp .;path\\to\\mysql-connector-java-8.0.x.jar TypingSpeedTester.java`

## Run
`java -cp .;path\\to\\mysql-connector-java-8.0.x.jar TypingSpeedTester`

## Features
- Live WPM and accuracy
- Save result to MySQL
- Top 10 leaderboard
- Clear/restart
