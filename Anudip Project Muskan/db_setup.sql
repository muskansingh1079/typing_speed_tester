CREATE DATABASE typing_test;
USE typing_test;

CREATE TABLE results (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(100) NOT NULL,
  wpm DOUBLE NOT NULL,
  accuracy DOUBLE NOT NULL,
  totalChars INT NOT NULL,
  correctChars INT NOT NULL,
  elapsedSeconds DOUBLE NOT NULL,
  testDate DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE USER 'typer'@'localhost' IDENTIFIED BY 'typerpwd';
GRANT ALL ON typing_test.* TO 'typer'@'localhost';
FLUSH PRIVILEGES;
