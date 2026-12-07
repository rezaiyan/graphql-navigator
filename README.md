# GraphQL Navigator

[![Build](https://github.com/rezaiyan/graphql-navigator/actions/workflows/build.yml/badge.svg)](https://github.com/rezaiyan/graphql-navigator/actions/workflows/build.yml)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](LICENSE)

IntelliJ / Android Studio plugin: Cmd+click (Go to Declaration) navigation for GraphQL.

In `.graphql` / `.gql` files:

| Click on | Goes to |
|---|---|
| `...SomeFragment` | `fragment SomeFragment on …` |
| a field (any depth, aliases and inline fragments included) | the field definition in the schema (`*.graphqls`) |
| `Type` in `on Type`, or a variable type (`$input: SomeInput!`) | the type definition in the schema |

In schema files (`*.graphqls`, `schema.graphql`):

| Click on | Shows |
|---|---|
| a field definition | every selection of that field, listed as `File.graphql:line` |
| a type definition | `on Type`, variable types and references in the schema |
| a type reference (`node: Asset`) | the type definition |

It works without the JetBrains GraphQL plugin. Each lookup is scoped to the nearest folder above the file that
holds a schema or GraphQL config, so several schemas in one repo (e.g. Apollo services) don't mix.

Works in IntelliJ-based IDEs from 2024.3 (build 243) on, including Android Studio.

## Install

Download `graphql-navigator-<version>.zip` from the latest build (Actions → Build → artifacts) or build it
yourself, then Settings → Plugins → ⚙️ → Install Plugin from Disk… and restart.

If `.graphql` files open as plain text, check Settings → Editor → File Types: `*.graphql` should belong to the
GraphQL file type. As plain text, the whole file is one element, so Cmd+click underlines all of it.

## Build

Needs JDK 21 or newer. Gradle downloads IntelliJ IDEA 2024.3 (the oldest supported version) to compile against.

| Command | Does |
|---|---|
| `./gradlew buildPlugin` | builds `build/distributions/graphql-navigator-<version>.zip` |
| `./gradlew test` | runs the unit tests (sample schema in `src/test/resources/library`) |
| `./gradlew runIde` | starts an IDE with the plugin installed, for trying it out |
| `./gradlew verifyPlugin` | checks binary compatibility with the recommended IDE versions |

To compile against an IDE you already have instead of downloading one:

```bash
./gradlew buildPlugin -PlocalIde="/Applications/IntelliJ IDEA.app"
```

### Check the resolver against a real schema

`resolverCheck` resolves every name in every `.graphql` file under a folder and reports what didn't resolve
(add a file name to print what each of its names resolves to); `usagesCheck` lists the usages of the given types
or fields:

```bash
./gradlew resolverCheck --args="path/to/graphql/service SomeQuery.graphql"
./gradlew usagesCheck --args="path/to/graphql/service Query.someField SomeType"
```

### Publishing

`./gradlew publishPlugin` uploads to JetBrains Marketplace. It reads the Marketplace token from `PUBLISH_TOKEN`
and the signing key from `CERTIFICATE_CHAIN`, `PRIVATE_KEY` and `PRIVATE_KEY_PASSWORD`.

## Known limitations

- Argument names (`book(id: …)`) and directives are not navigable.
- A field selected through an interface (`node { id }`) resolves to the interface's field, so its usages are listed
  on the interface, not on each implementing type.
- Usages are shown in the "Choose Declaration" popup, not the Find Usages tool window.

## License

[Apache License 2.0](LICENSE)
