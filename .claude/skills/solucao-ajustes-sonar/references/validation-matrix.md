# Matriz de validacao

Escolher comandos a partir dos arquivos reais do projeto. Nao inventar ferramenta ausente.

| Ecossistema | Detectar por | Compilar/verificar | Testes | Analise local possivel |
|---|---|---|---|---|
| Maven/Java | `pom.xml`, `mvnw` | `./mvnw -q -DskipTests compile` | `./mvnw test` | `./mvnw sonar:sonar` se configurado |
| Gradle/JVM | `build.gradle*`, `gradlew` | `./gradlew classes` | `./gradlew test` | `./gradlew sonar` se configurado |
| Node/TS/JS | `package.json` | script `build` ou `tsc --noEmit` | script `test` | script Sonar/lint configurado |
| .NET | `*.sln`, `*.csproj` | `dotnet build` | `dotnet test` | SonarScanner se instalado/configurado |
| Python | `pyproject.toml`, `requirements*.txt` | compilacao/import checks configurados | `pytest`/runner configurado | SonarScanner se configurado |
| Go | `go.mod` | `go build ./...` | `go test ./...` | SonarScanner se configurado |

Regras:
- Preferir wrappers do repositorio (`mvnw`, `gradlew`).
- Nao instalar dependencia nem atualizar lockfile sem necessidade e autorizacao.
- Aplicar timeout razoavel e registrar comando, codigo de saida e resumo.
- Se o projeto for grande, executar primeiro teste focal e depois suite viavel.
- Nunca converter ausencia de comando Sonar em confirmacao de que a issue desapareceu.
