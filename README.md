# GraphQL Navigator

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

## Build

```bash
./build.sh
```

This writes `out/graphql-navigator.jar`. Install it with Settings → Plugins → ⚙️ → Install Plugin from Disk…,
then restart.

Written in Kotlin. There is no Gradle setup yet: `build.sh` compiles straight against an installed IDE's jars,
with the Kotlin compiler bundled in that IDE (so the Kotlin version matches what the IDE runs). The IDE provides
the Kotlin standard library at runtime, so it isn't packaged. It uses the first app in `/Applications` or
`~/Applications` that ships a Kotlin compiler; to choose one:

```bash
IDE="/Applications/IntelliJ IDEA.app/Contents" ./build.sh
```

| Command | Does |
|---|---|
| `./build.sh` or `./build.sh jar` | build the plugin jar |
| `./build.sh check <graphql dir> [SomeQuery.graphql]` | build, then run `ResolverCheck` |
| `./build.sh usages <graphql dir> Query.someField SomeType` | build, then run `UsagesCheck` |
| `./build.sh clean` | delete `out/` |

## Check the resolver against a real schema

No IDE needed. `ResolverCheck` resolves every name in every `.graphql` file under a folder and reports what
didn't resolve (pass a file name to print what each of its names resolves to); `UsagesCheck` lists the usages
of the given types or fields:

```bash
./build.sh check path/to/graphql/service SomeQuery.graphql
./build.sh usages path/to/graphql/service Query.someField SomeType
```

## Before open-sourcing

- Pick a license and add `LICENSE`.
- Move to the IntelliJ Platform Gradle Plugin for builds, Marketplace publishing and `runIde`.
- Turn `ResolverCheck` / `UsagesCheck` into unit tests with a small sample schema (don't ship a private schema).
- Not handled yet: argument names; usages of a field selected through an interface show on the interface only.
