# AGENTS.md

Jenkins Log Parser Plugin (`org.jenkins-ci.plugins:log-parser`). Parses build console logs with
regex rules and marks lines as error/warning/info/debug.

## Build and test
- `mvn compile` / `mvn test` (use `./mvnw` if no Maven installed). Requires network for the Jenkins parent POM.
- Run one test: `mvn test -Dtest=DuplicateFilterTest`.
- Tests use JUnit 5, AssertJ and Mockito (`@ExtendWith(MockitoExtension.class)`), in `src/test/java`.

## Layout
- `src/main/java/hudson/plugins/logparser/`
  - `LogParserPublisher`: post-build step, config fields via `@DataBoundSetter`.
  - `LogParserParser`: parses the log and writes the colored HTML; counts per status/section.
  - `LogParserStatusComputer` + `ParsingStrategy` (`Classic`/`Stream`): runs on the agent, returns line number -> status.
  - `DuplicateFilter`: implements the "Ignore duplicate matches" option.
- `src/main/resources/hudson/plugins/logparser/<Class>/config.jelly` and `help-<field>.html`: UI and help.

## Conventions
- Always add or update tests with every change; put pure logic in small package-private classes so it is unit-testable
  without a running Jenkins.
- New options are opt-in (default off) so existing jobs keep their behavior.
- A new publisher option needs: field, `@DataBoundSetter`, `config.jelly` entry, `help-<field>.html`, test.
- Do not commit unless asked. Update `CHANGELOG.md` only when asked.
