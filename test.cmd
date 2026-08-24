@echo off
REM FoodExpress - run the JUnit 5 test suite.
setlocal
set "JAVA_HOME=C:\Users\ASUS\tools\jdk-21.0.12.1+1"
set "PATH=%JAVA_HOME%\bin;C:\Users\ASUS\tools\apache-maven-3.9.9\bin;%PATH%"
call mvn clean test %*
