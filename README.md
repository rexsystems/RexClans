<p align="center"><img src=".github/icon.png" width="128"></p>

# RexClans

Clans for Paper, Purpur, and Folia. Players start a clan, invite friends, rank them up, fill a shared bank, level the clan through PvP and playtime, buy upgrades, make allies and enemies, and fight wagered clan wars with a live boss bar. Lighter than Factions: no land claims, just the clan.

<p>
  <img src="https://img.shields.io/badge/Minecraft-1.21%2B-62B47A?style=for-the-badge" alt="Minecraft 1.21+">
  <img src="https://img.shields.io/badge/Java-21-blue?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/Folia-supported-orange?style=for-the-badge" alt="Folia supported">
</p>

## Features

- **Everything included.** Bank, wars, leaderboards, chest and upgrades are part of the plugin, not paid add-ons
- **Roles you can shape.** Five ranks by default (Recruit to Leader) with 13 permissions each. Servers set the defaults in config, and each clan leader can change them for their own clan in a menu
- **Clan bank** with Vault, a deposit and withdraw history, and a limit you raise with upgrades
- **Levels and XP** from player kills, enemy kills, war kills, playtime and war wins. Anti-farm: the same killer gets XP for the same victim once per cooldown
- **Level rewards** that run commands for every online member, or once for the clan
- **Six upgrades** bought with bank money: member slots, homes, chest rows, ally slots, bank limit and XP boost, each tier gated by clan level
- **Allies and enemies.** Alliances need both sides to agree. Allies can't hurt each other unless both clans turn on ally friendly fire
- **Clan wars.** Declare, accept, wager bank money, prepare, fight. First to the kill target or most kills when time runs out wins. Live boss bar with the score, kill messages, prize pot with an optional tax, cooldown between rematches. Wagers are held in escrow and returned after a crash or restart
- **Friendly fire control** for melee, arrows, tridents, splash and lingering potions, TNT and tamed pets. Clans can turn it on for themselves
- **Clan chat and ally chat** with `/cc`, `/ac`, a toggle, or a quick `@` and `@@` prefix. Staff spy included
- **Clan homes** with warmup, cooldown and cancel on move or damage
- **Shared clan chest** that can't be duplicated: saved on close, locked to one viewer on Folia, emptied safely on disband
- **10 menus**: clan overview, members, member management, upgrades, homes, allies and enemies, leaderboards, settings, role permissions, and a clan browser for players without a clan
- **Leaderboards** by score, level, kills, KDR, bank, members or war wins, with a score formula you can weight
- **Level perks**: optional potion effects for clans above a level
- **PlaceholderAPI** placeholders for chat, TAB and scoreboards, including relational colors so clan mates show green and enemies red above heads
- **SQLite or MySQL**, written on a background thread. Every clan is one JSON row, so updates never need database migrations
- Join modes (invite, request, open), join requests with clickable accept, clickable invites, a rejoin cooldown against clan hopping, MOTD, description, colored tags with gradients (permission based, and only safe formatting is allowed), banned words, clickable confirmations for disband, leave and transfer
- Developer API and events: create, disband, join, leave, level up, war start and war end

## Requirements

- Java 21
- Paper, Purpur, or Folia 1.21 or newer
- Vault and an economy plugin, optional, for the bank, costs and war wagers
- PlaceholderAPI, optional, for placeholders

## Install

1. Put the jar in `plugins/`
2. Restart
3. Edit `plugins/RexClans/config.yml`
4. Run `/clanadmin reload`

## Commands

| Command | What it does |
|---|---|
| `/clan` | Clan menu, or the clan browser if you have no clan |
| `/clan create <name> <tag>` | Start a clan |
| `/clan invite <player>` / `join <clan>` / `deny <clan>` | Invites |
| `/clan requests [accept\|deny <player>]` | Join requests for clans in request mode |
| `/clan leave` / `disband` | Leave or delete the clan (asks to confirm) |
| `/clan kick\|promote\|demote <player>` | Manage members |
| `/clan transfer <player>` | Hand the clan to someone else |
| `/clan info [clan\|player]` / `list` / `top [metric]` | Look up clans |
| `/clan bank` / `deposit <amount\|all>` / `withdraw <amount\|all>` / `bank log` | Clan bank |
| `/clan home [name]` / `sethome [name]` / `delhome [name]` / `homes` | Clan homes |
| `/clan chest` | Shared chest |
| `/clan ally\|unally\|enemy\|neutral <clan>` | Relations |
| `/clan war declare <clan> [wager]` / `accept` / `deny` / `surrender` / `status` | Wars |
| `/clan upgrades` / `upgrade <type>` | Upgrades |
| `/clan perms` | Role permissions menu (leader) |
| `/clan tag <tag>` / `desc <text>` / `motd <text\|clear>` / `rename <name>` | Clan text |
| `/clan mode <invite\|request\|open>` / `ff` / `allyff` | Settings |
| `/clan chat [clan\|ally\|public]`, `/cc [message]`, `/ac [message]` | Chat channels |
| `/clanadmin ...` | Reload, save, spy, disband, set leader, rename, set tag, kick, add, bank, XP, level, upgrades, open chest, cancel war |

## Permissions

| Permission | Default | What it allows |
|---|---|---|
| `rexclans.use` | everyone | `/clan`, menus and clan chat |
| `rexclans.create` | everyone | Creating a clan |
| `rexclans.tag.color` | op | Colors and gradients in the tag |
| `rexclans.admin` | op | `/clanadmin` and chat spy |
| `rexclans.bypass.cost` | op | Free create, rename and tag change |
| `rexclans.bypass.cooldown` | op | No rejoin cooldown |
| `rexclans.bypass.home` | op | No home warmup or cooldown |
| `rexclans.bypass.join` | op | Join any clan without an invite |

Clan permissions (what each rank can do inside the clan) are set in the `roles` section of the config and in `/clan perms`.

## Placeholders

| Placeholder | Example |
|---|---|
| `%rexclans_tag_brackets%` | `[WLF]` with colors, empty without a clan. Add `_space` for a trailing space |
| `%rexclans_tag%`, `%rexclans_tag_plain%`, `%rexclans_name%` | Tag and name |
| `%rexclans_role%`, `%rexclans_role_display%` | Your rank |
| `%rexclans_level%`, `%rexclans_xp%`, `%rexclans_xp_next%`, `%rexclans_xp_progress%` | Level progress |
| `%rexclans_members%`, `%rexclans_members_online%`, `%rexclans_max_members%` | Members |
| `%rexclans_bank%`, `%rexclans_kills%`, `%rexclans_deaths%`, `%rexclans_kdr%`, `%rexclans_rank%` | Clan stats |
| `%rexclans_player_kills%`, `%rexclans_player_deaths%`, `%rexclans_player_kdr%` | Your stats in the clan |
| `%rexclans_at_war%`, `%rexclans_war_enemy%`, `%rexclans_war_score%`, `%rexclans_war_enemy_score%`, `%rexclans_war_time%` | Current war |
| `%rexclans_top_<metric>_<position>_<name\|tag\|value\|level\|members>%` | Leaderboards, e.g. `%rexclans_top_kills_1_name%` |
| `%rel_rexclans_relation_color%` | Relational: green for clan mates, aqua for allies, red for enemies (TAB nametags) |
| `%rel_rexclans_relation%`, `%rel_rexclans_tag%` | Relational relation name and colored tag |

Metrics: `score`, `level`, `kills`, `kdr`, `bank`, `members`, `wars`.

## Works with other Rex plugins

- **RexKoth**: give the capturing player's clan XP with a reward command: `clanadmin xp giveplayer {player} 500`
- **RexDuels**: clan mates can still duel each other, because `%rexduels_in_duel%` is in `friendly-fire.bypass-placeholders`
- **RexTags**: hand out a tag as a clan level reward: `tags give {player} veteran`
- **TAB**: use `%rel_rexclans_relation_color%` in the nametag prefix and `%rexclans_tag_brackets_space%` in the tab list

## Developer API

```java
RexClansAPI api = Bukkit.getServicesManager().load(RexClansAPI.class);
Clan clan = api.getClan(player.getUniqueId());
Relation relation = api.getRelation(a.getUniqueId(), b.getUniqueId());
api.addXp(clan, 100);
```

Events: `ClanCreateEvent` (cancellable), `ClanMemberJoinEvent` (cancellable), `ClanMemberLeaveEvent`, `ClanDisbandEvent`, `ClanLevelUpEvent`, `ClanWarStartEvent`, `ClanWarEndEvent`.

## Build

```
mvn clean package
```

The jar is in `target/`.

## License

AGPL-3.0
