<p align="center"><img src="assets/icon.png" width="128" height="128" alt="Doorman icon: an open door with warm light and a green check"></p>

# Doorman

**A Discord-powered whitelist for Paper and Folia.** Players who are not on the list get a short code when they try to join, apply with `/apply <code>` on your Discord server, and a moderator lets them in with one click.

> Status: beta. Download on [Modrinth](https://modrinth.com/project/doorman-nicompter), [Hangar](https://hangar.papermc.io/Nicompter/Doorman) or from the [GitHub releases](https://github.com/Nicompter/doorman/releases).

## How it works

1. A new player joins and is kicked with a message: *"Join our Discord and type `/apply K7QM3X`."*
2. On Discord they run `/apply K7QM3X` and fill in a short form (your questions, up to five).
3. The application shows up in your review channel with **Approve** and **Deny** buttons.
4. On approval the player can join right away, is added to the vanilla whitelist, gets an optional Discord role and a direct message. On denial they get the reason.
5. If they leave your Discord server later, they lose access automatically (optional).

Moderators can also decide in game or in the console with `/doorman approve <player>`, so Doorman works even without Discord.

## Requirements

- Paper or Folia **26.1 – 26.3**, Java 25
- A Discord bot (free, takes five minutes, see below)

## Installation

1. Put `Doorman-Paper-<version>.jar` into `plugins/` and start the server once. Paper downloads JDA and HikariCP on the first start.
2. Create a Discord bot:
   - Go to <https://discord.com/developers/applications> → **New Application**.
   - **Bot** → **Reset Token**, copy the token into `discord.token` in `plugins/Doorman/config.yml` (or set the environment variable `DOORMAN_DISCORD_TOKEN`).
   - Still under **Bot**, switch on **Server Members Intent** (needed for `remove-on-leave`).
   - **OAuth2 → URL Generator**: scopes `bot` and `applications.commands`; permissions *Send Messages*, *Embed Links*, *Read Message History* and *Manage Roles* (only if you use `member-role-id`). Open the URL and add the bot to your server.
3. In Discord, turn on **Developer Mode** (Settings → Advanced), then right-click to copy the IDs of your server (`guild-id`) and review channel (`review-channel-id`).
4. Optional: set `reviewer-role-ids`, `member-role-id`, `invite-link` and your `questions`.
5. Restart the server.

If `white-list=true` is set in `server.properties`, keep `sync-vanilla-whitelist: true` so approved players are added to it. You can also turn the vanilla whitelist off: Doorman does the checking.

## Commands

| Command | What it does |
|---|---|
| `/doorman pending` | Applications waiting for review |
| `/doorman approve <player>` | Let a player in (works without Discord too) |
| `/doorman deny <player> [reason]` | Turn a request down |
| `/doorman revoke <player>` | Remove a member |
| `/doorman info <player>` | Show a player's status |
| `/doorman reload` | Reload `config.yml` and texts |

Permission: `doorman.admin` (operators by default).

## Languages

English and German are built in (`language: en` or `de`). All texts are in `plugins/Doorman/lang/`. In-game texts use [MiniMessage](https://docs.advntr.dev/minimessage/format), Discord texts use Discord markdown.

## Storage

SQLite by default (a file in `plugins/Doorman`, nothing to set up). For several servers sharing one whitelist, use MySQL or MariaDB (`storage.type: mysql`).

## Statistics

Doorman sends anonymous usage statistics to [bStats](https://bstats.org/plugin/bukkit/Doorman/35940) (number of servers, Minecraft versions, storage type and similar). Turn it off with `metrics: false` in `config.yml`, or for all plugins in `plugins/bStats/config.yml`.

## Building

```bash
./gradlew build
```

The plugin jar is in `paper/build/libs/`. Needs JDK 25.

## Releasing

1. Add a section `## 0.2.0` with the changes to `CHANGELOG.md` and commit it.
2. Push a tag: `git tag v0.2.0 && git push origin v0.2.0`

The **Release** workflow then builds the plugin, creates the GitHub release with the notes from `CHANGELOG.md`, attaches the jar and uploads it to Modrinth and Hangar with the same notes as changelog. It also updates the project description on both from `docs/modrinth/description.md`. Versions below 1.0.0 and versions with a suffix such as `1.2.0-beta.1` are published as beta (the *Snapshot* channel on Hangar). Publishing a GitHub release by hand works too: then its text is the changelog.

The workflow needs the repository secrets `HANGAR_API_TOKEN` (a Hangar API key with *create_version* and *edit_page*) for [Hangar](https://hangar.papermc.io/Nicompter/Doorman) and `MODRINTH_TOKEN` (a Modrinth personal access token with the *Create versions* and *Write projects* scopes). The Modrinth project is [doorman-nicompter](https://modrinth.com/project/doorman-nicompter); to upload to another one, set the repository variable `MODRINTH_PROJECT`.

To check the upload without sending anything: `MODRINTH_TOKEN=x ./gradlew :paper:modrinth -PreleaseVersion=0.1.0 -PmodrinthDebug=true`

## Project layout

| Module | Contents |
|---|---|
| `core` | The workflow (codes, applications, decisions), storage and the event bus. No platform code. |
| `discord` | The Discord bot: `/apply`, the form, review buttons, DMs and roles. |
| `paper` | The plugin for Paper and Folia: login check, commands, vanilla whitelist sync. |
| `velocity` | Planned: one whitelist for a whole network, checked on the proxy. |

Everything that happens goes through the event bus in `core` (`CodeIssued`, `RequestSubmitted`, `RequestApproved`, `RequestDenied`, `MemberRevoked`). Later versions will let you forward these events to webhooks and other services.

## Roadmap

- **0.1** – Discord application flow, review buttons, in-game commands, SQLite/MySQL, English and German
- **0.2** – Velocity support, in-game application via Minecraft's dialog windows, LuckPerms role sync
- **0.3** – Event bridge: send any Doorman or server event to webhooks, Discord channels or HTTP

## Support

Questions or need help setting up? Join the [Doorman Discord](https://discord.com/invite/Z2mgRjB9CY). Bugs and ideas go to the [issue tracker](https://github.com/Nicompter/doorman/issues).

## License

MIT, see [LICENSE](LICENSE).
