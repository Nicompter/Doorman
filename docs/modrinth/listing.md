# Modrinth listing: fields

Copy these into the project settings on Modrinth.

| Field | Value |
|---|---|
| Name | Doorman |
| URL slug | `doorman-nicompter` |
| Project type | Plugin |
| Summary (max 256 characters) | A Discord-powered whitelist. New players get a code when they try to join, apply with /apply on your Discord server, and your moderators let them in with one click. |
| Primary category | Management |
| Additional categories | Social, Utility |
| Environment | Server-side only |
| License | MIT |
| Source code | https://github.com/Nicompter/doorman |
| Issue tracker | https://github.com/Nicompter/doorman/issues |
| Discord invite | https://discord.com/invite/Z2mgRjB9CY |
| Icon | `assets/icon-square.png` (512 × 512, square: Modrinth rounds the corners itself) |

## Version upload

New versions are uploaded automatically by `.github/workflows/release.yml` when a GitHub release is published. The fields below are what it sends.

| Field | Value |
|---|---|
| File | `Doorman-Paper-<version>.jar`, built by the release workflow |
| Version number | `0.1.0` |
| Version title | Doorman 0.1.0 |
| Release channel | Release, or Beta for a GitHub pre-release |
| Loaders | Paper, Purpur, Folia |
| Game versions | 26.1, 26.1.1, 26.1.2, 26.2, 26.3 |
| Dependencies | none |

Changelog for 0.1.0:

```
First public release.

- Join codes: players without access get a short code in the kick screen
- /apply on Discord with an application form (up to 5 questions)
- Review channel with Approve / Deny buttons, deny with a reason
- Direct messages to applicants, optional member role
- Access is removed when a player leaves the Discord server (optional)
- /doorman commands in game and in the console, works without Discord too
- SQLite or MySQL/MariaDB, English and German texts
```

## Gallery (suggested order)

1. **Application in the review channel**: the review message with answers and the Approve / Deny buttons
2. **Kick screen with the code**: what a new player sees in Minecraft
3. **Application form**: the /apply form in Discord
4. **Approved**: the green review message after approval
5. **Welcome DM**: the direct message the player gets
