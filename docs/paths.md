# Paths (provisional)

One way of writing where a value sits in a message. Used in every field of kind PATH, in the Change and Router nodes, in `Message.valueAt` / `withValueAt`, and by "copy path" in the preview.

**Status:** provisional: may change before 1.0.

## Syntax

```
path      = root *( "." name / "[" index "]" / "[" quoted "]" )
root      = "payload" / "vars" / "secrets" / "tags" / "priority" / "attachments" / "error" / "history" / "id" / "traceId" / "parentId"
name      = letter or "_" followed by letters, digits, "_" or "-"
index     = a non-negative integer (array position), or a negative integer on history only
quoted    = a double-quoted string, for names that are not a plain name
```

Examples:

| Path | Meaning |
|---|---|
| `payload` | The whole payload. |
| `payload.customer.id` | A field. |
| `payload.items[0].price` | An array element. |
| `payload["content-type"]` | A field whose name needs quoting. |
| `tags` | The tags, as an array of strings. |
| `priority` | The priority, as a number. |
| `attachments.photo.size` | Metadata of an attachment: `name`, `contentType`, `size`, `checksum`. |
| `error.what` | The error record, on a message that left by an error output. |
| `vars.baseUrl` | A namespace variable (since Node API 0.18; see below). |
| `secrets.anthropic` | A secret the node may use, as text (since Node API 0.19; see below). |

## Namespace variables: `vars`

`vars` reads the **namespace variables**: plain configuration set on a namespace in Settings › Variables and exported
with it, such as a base URL, a room name or a threshold, used in many nodes and changed in one place. So
`{{vars.baseUrl}}/api/{{payload.id}}` works in every field that takes templates, in every node type, and `vars.limit`
works in every field that holds a path.

- A message sees the variables of the namespace of **the node handling it**, as deployed now: a change takes effect at
  the next deploy. A message that moves on to a node in another namespace (Link Out to Link In, a component) sees that
  namespace's there.
- A value is always text: a number or true or false set is kept as its text (`vars.limit` reads `"5"`; a JS Function
  writes `Number(vars.limit)`). An object or a list is refused when it is set: use several variables, or keep JSON as text. A name that is not a plain name is quoted:
  `vars["room name"]`. `vars` alone is all of them, as one object.
- **Read-only.** Writing to a `vars` path is an error: `A variable cannot be changed by a flow: change it in Settings › Variables.`.
- **A variable that is not set** reads as nothing, as a missing payload path does (nothing in a template, `null` with
  `{{json …}}`). The draft check warns at deploy where it can see the reference, and the node's log says so once per
  name when it happens.
- Variables are not part of the message: they are not saved, logged or counted with it. They are **not secret:
  never put a secret in one** (an API key goes in a secret): they are shown in Settings, exported with the namespace,
  readable through the API, and a template copies them into messages and logs. `vars` never reaches a secret, by any name (`secrets` does, below). They are not context either (flows write context at run time).
- In Java: `Path` reads them through `Message.namespaceVariables()`. A message the engine did not make (a test's own
  `Message`) has none, unless it implements that method; the node test harness sets them.

## Secrets: `secrets`

`secrets` reads a **secret**: `{{secrets.anthropic}}` becomes the secret's value at that moment, in every field that
takes templates, in every node type (HTTP Request's header `x-api-key: {{secrets.anthropic}}`, a key in a URL's path or
query). Secrets keep keys out of the configuration and change in one place.

- The secret is the one **the node handling the message** may use under that name: its namespace's, else a server
  secret shared with that namespace (the same lookup as a secret field such as HTTP Request's Bearer token). One that
  is not shared looks exactly like one that does not exist. Read when the placeholder is filled in: a changed secret is
  used at once.
- One secret per path: `secrets.name`, or `secrets["a name"]`. `secrets` alone and anything after the name
  (`secrets.a.b`) are not paths. The value is text.
- **A secret that does not exist is an error**, never an empty value: the message goes to the error output with
  `No secret 'anthropic' for this node: secrets.anthropic could not be filled in. Add it in Settings › Secrets (a server secret must be shared with this namespace).`, the same
  words in every node type, and nothing is sent. The draft check warns at deploy: `No secret named 'anthropic'.`
- **Read-only.** Writing to a `secrets` path is an error: `A secret cannot be changed by a flow: change it in Settings › Secrets.`
- **Where the value goes.** In a node's own fields that go to the wire (a header, a URL, a body sent) the value goes
  straight out and never enters a message. A field that writes into the message (Template's text, Change's value) puts
  the value into the message: from then on it is message data, shown by the message log and Debug and kept with waiting
  messages like any other. The draft check warns about it once per node and secret, never blocks.
- **What is shown.** The draft, an export or a bundle hold the placeholder text, never the value. Where a node shows what
  it rendered (its words, log, the URL in its output or error) it uses `Path.renderShown` / `renderUrlShown`, which put the
  readable form `‹secret anthropic›` (`Path.shownSecret`) in place of each secret and never read it; the engine also
  blanks known secret values in log lines, statuses and errors.
- **Scripts cannot read secrets:** JS Function has no `secrets`, and its `message.valueAt` refuses a `secrets` path.
- In Java: `Path` reads them through `Message.secretValue(name)`; a missing one throws `SecretMissing` (an
  `IllegalArgumentException`). A message the engine did not make (a test's own `Message`) has none, unless it implements
  that method; the node test harness sets them. Never render a template that came in a message: only node
  configuration may name a secret. A field whose result is written into the message says so with
  `@Field(intoMessage = true)`, one whose result is kept in the node's context with `@Field(intoContext = true)`, so the draft check can warn.

## Reaching into history

| Path | Meaning |
|---|---|
| `history[-1].payload.x` | One hop back: the message as it left the node before this one. `-2` is two hops back. |
| `history["Fetch customer"].payload.x` | The most recent hop through a node with that name. |
| `history[type:http-in].payload.body` | The most recent hop through a node of that node type. |

After the selector, a hop offers `payload`, `tags`, `priority`, `attachments`, `nodeName`, `nodeTypeId`, `output` and `at`.

## Rules

- **Reading a path that does not exist gives nothing** (null in Java, no value in a template). It is not an error.
- **Writing** is allowed under `payload` only (never under `vars`), plus `tags` and `priority` as a whole. Missing objects on the way are created; writing past the end of an array is an error.
- **In text fields,** `{{path}}` is replaced by the value: strings as they are, other values as JSON, and a missing path or a JSON null as nothing. `{{{path}}}` means the same there (it differs only in URL fields, below). `{{` is written `\{{` to mean itself. Three braces are always one placeholder, never `{` followed by `{{path}}`; a `}` that closes nothing is ordinary text, so `{"n":{{payload.n}}}` gives `{"n":42}`.
- **`{{json path}}` always inserts JSON** (since Node API 0.9): a string is quoted and escaped, numbers, booleans, objects and lists are JSON as before, and a missing path or a JSON null gives `null`. Use it wherever the text you write is JSON: `{"value": {{json payload.text}}}` stays valid whatever the text holds (a quote, a newline), where `{"value": "{{payload.text}}"}` breaks on a quote and `{"value": {{payload.text}}}` breaks on any text. The word `json` and at least one space come first; `{{json}}` and `{{json.x}}` are read as paths (with no root `json`, so they are invalid). `{{{json path}}}` means the same. In URL fields the JSON text is then encoded like any value (`?q={{json payload.city}}` gives `?q=%22New%20York%22`). The draft check gives a hint on a template field whose text looks like JSON and has a plain `{{path}}` outside quotes.
- **Paths are case-sensitive.**

## Templates in URLs

A field that holds a URL (such as HTTP Request's URL) is rendered with `Path.renderUrl`, which encodes values so that a value can never change the shape of the URL. There are two forms of placeholder and three rules.

| Form | Meaning in a URL field |
|---|---|
| `{{path}}` | The value as one URI component: percent-encoded. |
| `{{{path}}}` | The value as it is, never encoded. For a host, a base URL, or a value that is already a ready piece of URL. |

1. **The whole field is one placeholder** (`{{payload.url}}` or `{{{payload.url}}}`, spaces around it allowed): the value is inserted as it is, with either form, so a field holding a whole URL keeps working.
2. **Before the path** (scheme, user info, host and port): `{{path}}` is an error naming the placeholder, for example `{{payload.host}} is in the host part of the URL; write {{{payload.host}}} to insert it as it is`; `{{{path}}}` is inserted as it is. Encoding a host would only break it, and inserting a message's value silently unencoded would make `{{path}}` mean two things. **A namespace variable is the exception** (since Node API 0.18): before the path of a URL, a `{{vars.…}}` goes in as it is, because encoding an address would break it; a `{{payload.…}}` there is still refused, because message data must not choose the host. So `{{vars.baseUrl}}/api/{{payload.id}}` works with `baseUrl` = `https://api.test:8443/v2`. After the path starts, `{{vars.name}}` is encoded like any `{{path}}`. **A secret** (since Node API 0.19) is accepted before the path too and is **encoded there as everywhere** (user info: `https://me:{{secrets.pw}}@host` encodes `:` and `@`); `{{{secrets.name}}}` goes in as it is, and so does a whole-field `{{secrets.hook}}` (a webhook URL kept as a secret). A value `.` or `..` is refused in words that never show it.
3. **Everywhere else** (path, query, fragment): the value of `{{path}}` is percent-encoded as a URI component. It is turned into text first as in any template (strings as they are, other values as JSON), then encoded as UTF-8 bytes: `A-Z a-z 0-9 - . _ ~` stay, every other byte becomes `%XX` (upper-case hex). So `/ ? & = # % +` are all encoded, and a space becomes `%20` (never `+`).

**Where the path starts** is decided from the template's own text, never from the values, so a value cannot move the boundary:
- If the text outside placeholders contains `://` with no `/`, `?` or `#` before it, the path starts at the first `/`, `?` or `#` after the `://`.
- If the text starts with `//` (a protocol-relative URL such as `//{{{payload.host}}}/items`), the path starts at the first `/`, `?` or `#` after that `//`, so the host rule applies there too.
- Otherwise (no `scheme://` and no leading `//`) it starts at the first `/`, `?` or `#` of the text.
- A placeholder before that character, including one directly before it, is before the path. If the text has no such character, every placeholder is.

**Already-encoded values are encoded again, on purpose.** `a%20b` in `{{path}}` becomes `a%2520b`: a value cannot say whether its `%` is meant literally, and guessing would make some values impossible to send. If a value is already encoded, write `{{{path}}}`.

**A value that is exactly `.` or `..` is an error** for `{{path}}` (in `renderUrl` and `renderUrlPath`), naming the placeholder: `.` is unreserved, so encoding would leave a dot segment that climbs out of the path, and `%2E` is not used instead because URL normalisers turn it back into a dot. Values that only contain dots (`a.b`, `...`) are fine. Node types still check the final address for dot segments as a second line of defence.

**A missing path or a JSON null** inserts nothing, in every part and with both forms, as in any template.

**The template's own text is never encoded**: write it as a valid URL yourself. `\{{` still means `{{`.

Examples, with `payload` = `{"city": "New York", "q": "a&b=c", "host": "api.test", "port": 8443, "id": "a%20b", "base": "https://api.test/v1", "url": "https://x.test/?a=1 2"}`:

| Template | Result |
|---|---|
| `https://api.test/weather/{{payload.city}}` | `https://api.test/weather/New%20York` |
| `https://api.test/search?q={{payload.q}}&n=1` | `https://api.test/search?q=a%26b%3Dc&n=1` |
| `https://api.test/p#{{payload.city}}` | `https://api.test/p#New%20York` |
| `https://api.test/items/{{payload.id}}` | `https://api.test/items/a%2520b` (encoded again) |
| `https://api.test/items/{{{payload.id}}}` | `https://api.test/items/a%20b` |
| `https://{{{payload.host}}}:{{{payload.port}}}/x` | `https://api.test:8443/x` |
| `https://{{payload.host}}/x` | error: `{{payload.host}} is in the host part of the URL; write {{{payload.host}}} to insert it as it is` |
| `https://api.test:{{payload.port}}/x` | error: `... is in the port of the URL ...` |
| `{{{payload.base}}}/cities/{{payload.city}}` | `https://api.test/v1/cities/New%20York` |
| `{{payload.base}}/cities` | error: `{{payload.base}} is before the first '/', '?' or '#' of the URL; ...` |
| `{{payload.url}}` | `https://x.test/?a=1 2` (whole field: as it is) |
| `{{vars.baseUrl}}/cities/{{payload.city}}`, `baseUrl` = `https://api.test/v1` | `https://api.test/v1/cities/New%20York` (a variable before the path: as it is) |
| `https://api.test/x?a={{payload.none}}` | `https://api.test/x?a=` |

**A value meant as a sub-path needs `{{{path}}}`.** `{{path}}` encodes `/` as `%2F`, so `/files/{{payload.dir}}` with `dir` = `a/b` gives `/files/a%2Fb`, one path segment. `/files/{{{payload.dir}}}` gives `/files/a/b`.

In Java: `Path.renderUrl(template, message)`. The errors are `IllegalArgumentException`s, like every other `Path` error; a node type turns them into a `NodeError` so the message leaves by the error output. `Path.checkUrlTemplate(text)` returns, as a list of texts, every problem that depends only on the template (a `{{path}}` before the path, an unclosed placeholder, an invalid path), so a node type's `validate` reports them before deploy; it is empty exactly when the template can be rendered.

### Relative URL templates

**A field that names a file or a folder** is rendered with `Path.renderFilePath(template, message)` (since 0.25), so that a value from the message can name something in the place the field names, but not lead out of it. It refuses a value that brings a `..` into the path (also one put together with the text around it, or right after a file area's name, as in `files:../x`), and a path that is empty once filled in. A `..` in the template itself, and anything from `{{vars.x}}` or `{{secrets.x}}`, is allowed. What it does not refuse, a node looks at itself: a value that starts with a drive or a host after other text (`C:/a`, `//host/a`: in a file area it stays inside, as plain parts of the path, but a node whose path goes to another system, such as SFTP or a drive, checks it); a last part that is empty or `.` because of a value, which names the folder; a part that another system may read as `..`, such as `...` or dots with a space after them, on Windows (for the same nodes to check); and any other path, such as `/etc/x`, when the template begins with the value.

Node types that add their own base address (the Microsoft Graph, Google, SOAR and GOWA request nodes) take a template that is only a path, query and fragment, such as `/me/messages/{{payload.id}}` or `{{{payload.path}}}?x={{payload.q}}`. They render it with `Path.renderUrlPath(template, message)` and check it with `Path.checkUrlPathTemplate(text)`. The same rules apply, except:

- **The whole template is path, query and fragment:** there is no host rule, and every `{{path}}` is encoded as a component, wherever it is. A whole-field placeholder and every `{{{path}}}` are inserted as they are.
- **The result must start with `/`, `?` or `#`, or be empty, and must not start with `//`** (that would name another host). **Nor may it hold a `\` before its query or fragment:** a WHATWG URL parser (browsers, many proxies) reads `\` as `/`, so `/\evil.example/x` would name another host. A `{{path}}` value is encoded (`\` becomes `%5C`), so this only concerns the template's own text and `{{{path}}}` values; `checkUrlPathTemplate` reports a `\` in the template's own text. Surrounding spaces are stripped first. Anything else is an error naming the result, for example `@evil.example/x`, `evil.example`, or a whole `https://…` from a `{{{path}}}`.
- So a `{{path}}` at the very start only works when its value is empty, since its encoded value never starts with `/`. `checkUrlPathTemplate` reports it, and also a template whose own text starts with something other than `/`, `?` or `#`, or with `//`. A `{{{path}}}` at the start depends on its value, so only rendering checks it.

**This does not make the final address safe on its own.** The node type must still check that the address it builds from its base and this result is on the base's scheme, host and port: `Path` cannot know the base.

With `payload` = `{"id": "AA/b c", "path": "/a/b", "rel": "a/b", "q": "x&y", "abs": "https://evil.example/x"}`:

| Template | `renderUrlPath` |
|---|---|
| `/me/messages/{{payload.id}}` | `/me/messages/AA%2Fb%20c` |
| `/files/{{payload.rel}}` | `/files/a%2Fb` |
| `/files/{{{payload.rel}}}` | `/files/a/b` |
| `{{{payload.path}}}?x={{payload.q}}` | `/a/b?x=x%26y` |
| `{{payload.path}}?x={{payload.q}}` | error: the result `%2Fa%2Fb?x=x%26y` does not start with `/` (write `{{{payload.path}}}`) |
| `{{payload.path}}` | `/a/b` (whole field: as it is) |
| `{{{payload.abs}}}` | error: the result `https://evil.example/x` does not start with `/` |
| `//evil.example/x` | error: starts with `//` |
