# Doorman

**A Discord-powered whitelist for Paper and Folia.**
New players get a code when they try to join, apply on your Discord server, and your moderators let them in with one click. No more copying names from DMs into `/whitelist add`.

<!-- Screenshot: application in the review channel -->

## How it works

1. **A new player tries to join** and is kicked with a short code and your Discord invite:
   *"Join our Discord and type `/apply K7QM3X`."*
2. **They apply on Discord** with `/apply K7QM3X` and fill in your application form.
3. **Your team reviews** the application in a private channel and clicks **Approve** or **Deny**.
4. **Done.** The player can join right away and gets a welcome message. Denied players get your reason.

<!-- Screenshot: kick screen with the code -->

## Features

- 🔑 **Join codes**: no typing names, no typos. The code ties the Minecraft account to the Discord account.
- 📝 **Application form**: up to five questions of your own, short or long answers, required or optional.
- ✅ **One-click review**: Approve and Deny buttons in your review channel. Deny with a reason the player receives.
- 💬 **Direct messages**: applicants hear about the decision on Discord, with your server address on approval.
- 🏷️ **Member role**: approved players can get a Discord role automatically.
- 🚪 **Leave = lose access**: when someone leaves your Discord server, their access goes too (optional).
- 👥 **Account limit**: decide how many Minecraft accounts one Discord user may link.
- 🛠️ **Works without Discord too**: approve, deny and revoke with `/doorman` in game or in the console.
- 📋 **Vanilla whitelist sync**: approved players are added to `whitelist.json`, revoked ones removed.
- 🌍 **English and German** built in, every text editable with MiniMessage.
- 🗄️ **SQLite or MySQL/MariaDB**: one shared whitelist for several servers with MySQL.
- ⚡ **Paper and Folia**, Java 25, Minecraft 26.1 to 26.3.

<!-- Screenshot: welcome DM -->

## Setup in five minutes

1. Put the jar into `plugins/` and start the server once.
2. Create a Discord bot at the [Discord Developer Portal](https://discord.com/developers/applications), copy its token and switch on the **Server Members Intent**.
3. Invite the bot to your Discord server with the `bot` and `applications.commands` scopes.
4. Fill in `discord.token`, `discord.guild-id` and `discord.review-channel-id` in `plugins/Doorman/config.yml`.
5. Restart. Done.

Stuck somewhere? Ask on the [Doorman Discord](https://discord.com/invite/Z2mgRjB9CY).

The full step-by-step guide is in the [README on GitHub](https://github.com/Nicompter/doorman#installation).

## Commands

| Command | What it does |
|---|---|
| `/doorman pending` | Applications waiting for review |
| `/doorman approve <player>` | Let a player in |
| `/doorman deny <player> [reason]` | Turn a request down |
| `/doorman revoke <player>` | Remove a member |
| `/doorman info <player>` | Show a player's status |
| `/doorman reload` | Reload config and texts |

Permission: `doorman.admin` (operators by default).

## Coming next

- **Velocity support**: one whitelist for your whole network
- **Apply in game** with Minecraft's dialog windows, no Discord needed
- **LuckPerms** role sync
- **Event bridge**: send Doorman and server events to webhooks and other services

## Support

- 💬 **Questions or need help setting up?** Join the [Doorman Discord](https://discord.com/invite/Z2mgRjB9CY).
- 🐛 **Found a bug or have an idea?** [Open an issue on GitHub](https://github.com/Nicompter/doorman/issues).

Doorman is open source under the MIT license.
