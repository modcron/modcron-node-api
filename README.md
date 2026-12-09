# Modcron Node API

The Java library for building **node types** for [Modcron](https://github.com/modcron): the
building blocks of its flows. A Modcron plugin is a jar of node types (and optionally service types)
written against this API; a Modcron server loads it and runs its nodes.

- Package `com.modcron.node`: `@NodeType`, `ProcessNode`, `TriggerNode`, `Message`, `NodeHost`,
  `TriggerHost`, `@Field`, services, streams, the reply connector, and so on.
- The full reference is [`docs/node-api.md`](docs/node-api.md). Paths and templates are in
  [`docs/paths.md`](docs/paths.md); cron expressions in [`docs/cron.md`](docs/cron.md).
- [`example/`](example) is a complete plugin with one node type: copy it to start your own.

Licence: Apache 2.0 (see [LICENSE](LICENSE) and [NOTICE](NOTICE)).

## Getting the Node API

The Node API is not on Maven Central yet. Each release on this repository's
[Releases](https://github.com/modcron/modcron-node-api/releases) page has the jar, its pom, a sources
jar and their SHA-256 sums. Install it into your local Maven repository once:

```sh
mvn install:install-file -Dfile=modcron-node-api-0.7.0.jar -DpomFile=modcron-node-api-0.7.0.pom
```

and depend on it with `provided` scope (the server supplies it at run time; never bundle it):

```xml
<dependency>
  <groupId>com.modcron</groupId>
  <artifactId>modcron-node-api</artifactId>
  <version>0.7.0</version>
  <scope>provided</scope>
</dependency>
```

Or build it from source: `mvn install` at the root of this repository (Java 26 or newer, Maven 3.9 or
newer).

## Building a plugin

See [`example/`](example):

1. Install the Node API (above).
2. In `example/`: `mvn package`. The jar in `example/target/` is a plugin.
3. Put the jar in your server's plugins folder (`<data directory>/plugins/`) or install it through
   the server's Plugins page, and the node type appears in the editor's palette.

The compiler runs the Node API's annotation processor (`<proc>full</proc>` in the example's pom). It
writes the list of node types and the Node API version the plugin was built against into the jar; the
server reads both.

**Testing your nodes:** testing a plugin against a real Modcron engine (the test harness,
`modcron-node-testing`) is **not available to plugin authors yet**: the engine it needs is not published. Until it
is, test your node's own logic with plain unit tests, and the whole node on a running server. The reference's
"Testing a node type" describes the harness as Modcron's own plugins use it.

## Versions

The Node API has its own version, apart from Modcron's. An addition to its public surface raises the
minor version; a removal or change raises the major version. Before 1.0, a removal raises the minor
version and is listed in `src/test/resources/node-api-removed-before-1.0.txt`.

**The promise to plugin authors:** a server runs a plugin built for the same major Node API version as
its own and a minor version that is not newer. A server with Node API 0.6 runs plugins built for 0.0
to 0.6, and refuses one built for 0.7 or 1.0. A server says its version in `GET /api/v1/server`
(`nodeApiVersion`).

**Branches and releases.** `main` is the last release; `next` is where work lands, and is never
rewritten: every commit on it is reviewed and goes on as a fast-forward. Each night every Modcron
repository is built and tested together from its `next`. When the Node API's `next` names a `-SNAPSHOT`,
a commit that changes only the version (`X.Y.0-SNAPSHOT` to `X.Y.0`) is put on it before that run; if
the run passes, the commit it tested becomes `main` and is released as `X.Y.0` (a tag, and the jar, pom,
sources, Javadoc and checksums on the Releases page), so a published Modcron server never carries an
unreleased Node API. The first addition after a release raises `next` to the next minor `-SNAPSHOT`. A
night whose run fails releases nothing, and `next` keeps the version (additions may still go into it)
until a run passes. Tests that draw random inputs run a fixed list of seeds in that nightly run, so it
is repeatable; exploring new seeds happens apart and never fails the run.

The public surface is recorded in `src/test/resources/node-api-surface.txt`; `NodeApiSurfaceTest`
fails when the surface changes without the version going up first. After a deliberate change, record
it with `mvn test -Dtest=NodeApiSurfaceTest -Dnode-api.record=true`.
