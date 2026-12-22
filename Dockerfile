# Этап 1. Сборка приложения
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /build

# Копирование конфигурации Maven
COPY pom.xml .

# Загрузка зависимостей
RUN mvn -B -ntp dependency:go-offline

# Копирование исходного кода
COPY src ./src

# Компиляция, тестирование и сборка JAR
RUN mvn -B -ntp clean verify

# Этап 2. Запуск приложения
FROM eclipse-temurin:17-jre-jammy AS runtime

WORKDIR /app

# Создание непривилегированного пользователя
RUN groupadd --system appgroup \
    && useradd --system --gid appgroup appuser \
    && mkdir -p /app/data \
    && chown -R appuser:appgroup /app

# Копирование исполняемого JAR-файла
COPY --from=build /build/target/personal-finance.jar /app/personal-finance.jar

# Настройка порта HTTP-сервера
ENV PORT=8080

EXPOSE 8080

# Запуск от непривилегированного пользователя
USER appuser

ENTRYPOINT ["java", "-jar", "/app/personal-finance.jar"]

# По умолчанию приложение запускается в режиме HTTP-сервера
CMD ["--web"]