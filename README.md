# DonutEconomy

Economy plugin I made for my SMP. Two currencies: money and shards (shards you earn just by being online).

- `/shop` GUI with quantity picker + confirm screen
- `/sell` box, drop items in and close it to sell
- `/bal`, `/shards`, `/pay`
- `/eco give|take|set <player> <amount> [money|shards]` for admins, amounts like `10k`, `1.5m`, `2b` work
- other plugins can add shop items and sell prices through the API (DonutSpawners uses this)
- mirrors balances into Skript vars (`{money::uuid}`, `{shards::uuid}`) so old scripts still read them
- imports balances from an old Skript `variables.csv` on first start

Data is saved to `plugins/DonutEconomy/balances.yml`.

## Permissions

| perm | default |
|---|---|
| `shop.admin` | op |

## Building

Needs Java 25. Made for Paper 26.3.

```
./gradlew build
```

Jar ends up in `build/libs/`.
