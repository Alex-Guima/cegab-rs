FROM maven:3-eclipse-temurin-25 AS build

# Define o diretório de trabalho
WORKDIR /app

# Copia todo o conteúdo da raiz do projeto (incluindo pom.xml)
COPY . .

# Executa o build do projeto
RUN mvn clean package -DskipTests

FROM registry.access.redhat.com/ubi9/openjdk-25:latest AS deploy

ENV LANGUAGE='pt_BR:pt'

# Copia os certificados corporativos e os registra no trust store do sistema (RHEL/UBI)
# update-ca-trust sincroniza tanto o OpenSSL quanto o cacerts do JDK, evitando que
# o cacerts seja resincronizado/sobrescrito e perca certificados importados via keytool
USER root
COPY certs/ /etc/pki/ca-trust/source/anchors/
RUN update-ca-trust extract && \
    echo "Certificados corporativos registrados no trust store do sistema" && \
    keytool -list -keystore "$JAVA_HOME/lib/security/cacerts" -storepass changeit | grep -i caixa

# Copia os arquivos gerados na etapa de build
COPY --from=build --chown=185 /app/target/quarkus-app/lib/ /deployments/lib/
COPY --from=build --chown=185 /app/target/quarkus-app/*.jar /deployments/
COPY --from=build --chown=185 /app/target/quarkus-app/app/ /deployments/app/
COPY --from=build --chown=185 /app/target/quarkus-app/quarkus/ /deployments/quarkus/

EXPOSE 8080

# Define o usuário que será utilizado para rodar a aplicação
USER 185

# Define as variáveis de ambiente necessárias para a execução da aplicação
ENV JAVA_OPTS_APPEND="-Dquarkus.http.host=0.0.0.0 -Djava.util.logging.manager=org.jboss.logmanager.LogManager"
ENV JAVA_APP_JAR="/deployments/quarkus-run.jar"

# Define o ponto de entrada do container, que é o script de execução do Quarkus
ENTRYPOINT [ "/opt/jboss/container/java/run/run-java.sh" ]

