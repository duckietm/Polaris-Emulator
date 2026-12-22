# CMS Command Reference

Every administrative command the emulator exposes to external CMS software, with
its key, payload fields, validation rules and response codes.

These commands are **transport-neutral**: the `data` object documented here is
identical whether the command is sent over the legacy **RCON** TCP listener or the
**CMS HTTP API** (see [`rcon-api-migration.md`](./rcon-api-migration.md)). Only the
request framing and authentication differ between transports.

> Source of truth: `polaris.messages.rcon.*` and the registrations in
> `RCONServer`. The machine-readable wire envelope is
> [`protocol/rcon-contract.json`](../protocol/rcon-contract.json).

## Request envelope

```json
{ "key": "givecredits", "data": { "user_id": 1, "credits": 500 } }
```

- `key` — command key. Matched case-insensitively with underscores removed, so
  `giveCredits`, `give_credits` and `GIVECREDITS` all resolve to the same command.
- `data` — the command-specific payload object documented below. Unknown fields
  are ignored; omitted optional fields fall back to their defaults.

### RCON transport
Raw JSON, one request per TCP connection, to `rcon.host:rcon.port`. Admission is
by IP allow-list (`rcon.allowed`) plus a per-address rate limit. The connection
receives the response and closes.

### HTTP transport
`POST /api/cms/command` on the game server port, with the same JSON body,
authenticated with an HMAC-signed request. Enable with `cms.api.enabled=true`.

**Routes** (all under `/api/cms`, all behind the Tier-1 IP allow-list):

| Method | Path | Needs key? | Purpose |
| ------ | ---- | ---------- | ------- |
| GET | `/api/cms` | no | Discovery index — lists these routes and which need a key |
| GET | `/api/cms/ping` | no | Liveness probe; returns `{"status":0,"message":"pong"}` |
| GET | `/api/cms/commands` | yes | Lists the commands the calling key is scoped for |
| POST | `/api/cms/command` | yes | Dispatch a command (`{key, data}`) |

The two no-key routes are still gated by `cms.api.allowed`, and the index only
reveals route names — never the command list (that stays behind auth + scope).

**Access control**
- **Tier 1 (network):** the direct peer must match `cms.api.allowed` (loopback by
  default; exact IPs or CIDR blocks, `;`-separated). Behind a reverse proxy,
  allow-list the proxy IP.
- **Tier 2 (request):** an HMAC-SHA256 signature over the request. Keys and all
  API tuning live in the **`emulator_api` database table** (not `config.ini`), so
  they can be managed and rotated from the CMS without a restart. Add a
  `cms.api.keys` row as `keyId|secret|scopes` (records `;`-separated). Scopes:
  `*`, `group:*` (e.g. `economy:*`), `group:command`, or a bare command key. The
  stress commands can never be called over HTTP regardless of scope.

**Settings (`emulator_api` table)** — `cms.api.enabled` and `cms.api.allowed` stay
in `config.ini`; everything below is a row in `emulator_api` (seeded by
migration), read live with a short cache:

| Key | Default | Meaning |
| --- | ------- | ------- |
| `cms.api.keys` | *(empty)* | `keyId|secret|scopes` records, `;`-separated |
| `cms.api.timestamp.skew.seconds` | `300` | max accepted timestamp skew |
| `cms.api.nonce.ttl.seconds` | `600` | replay-protection nonce window |
| `cms.api.max_payload_bytes` | `65536` | max request body size |
| `cms.api.require_tls` | `0` | require TLS for non-loopback callers |
| `cms.api.rate_limit.enabled` | `1` | per-IP rate limiting toggle |
| `cms.api.rate_limit.limit_for_period` | `120` | requests per refresh period |
| `cms.api.rate_limit.refresh_period_ms` | `1000` | refresh period (ms) |

**Required headers**

| Header | Value |
| ------ | ----- |
| `X-Cms-Key` | the key id |
| `X-Cms-Timestamp` | unix seconds; must be within `cms.api.timestamp.skew.seconds` (default 300) |
| `X-Cms-Nonce` | unique per request; a repeat within the window is rejected (409) |
| `X-Cms-Signature` | lowercase hex of `HMAC-SHA256(secret, keyId + "\n" + timestamp + "\n" + nonce + "\n" + rawBody)` |

The signature is computed over the **exact raw request body**, so sign the same
bytes you send.

**Example (PHP CMS)**

```php
$keyId = 'cms-main';
$secret = '...';                         // matches cms.api.keys
$body = json_encode(['key' => 'givecredits', 'data' => ['user_id' => 1, 'credits' => 500]]);
$ts = (string) time();
$nonce = bin2hex(random_bytes(16));
$sig = hash_hmac('sha256', "$keyId\n$ts\n$nonce\n$body", $secret); // lowercase hex

$ch = curl_init('http://127.0.0.1:30000/api/cms/command');
curl_setopt_array($ch, [
    CURLOPT_POST => true,
    CURLOPT_HTTPHEADER => [
        'Content-Type: application/json',
        "X-Cms-Key: $keyId",
        "X-Cms-Timestamp: $ts",
        "X-Cms-Nonce: $nonce",
        "X-Cms-Signature: $sig",
    ],
    CURLOPT_POSTFIELDS => $body,
    CURLOPT_RETURNTRANSFER => true,
]);
$response = curl_exec($ch); // -> {"status":0,"message":""}
```

The machine-readable envelope lives in
[`protocol/cms-api-contract.json`](../protocol/cms-api-contract.json).

## Response envelope

Always exactly two fields:

```json
{ "status": 0, "message": "" }
```

| `status` | Constant          | Meaning |
| -------- | ----------------- | ------- |
| `0`      | `STATUS_OK`       | Handled successfully. `message` may carry a note (e.g. `"offline"`). |
| `1`      | `STATUS_ERROR`    | Validation failed, bad input, or the command could not be applied. `message` describes why. |
| `2`      | `USER_NOT_FOUND`  | Target user does not exist. |
| `3`      | `ROOM_NOT_FOUND`  | Target room does not exist. |
| `4`      | `SYSTEM_ERROR`    | Internal error while handling (e.g. SQL failure). |
| `5`      | `INSUFFICIENT_FUNDS` | `takecredits` / `takepoints` only: the balance does not cover the amount, `message: "insufficient funds"`. Nothing was changed. |

Transport-level errors reuse the same envelope: `rate limited`, `payload too
large`, `invalid request`, `unknown command`, `command failed`.

Validation `message` values are the annotation messages listed per command below
(e.g. `"invalid user"`, `"invalid credits"`). When several fields are invalid, the
message for the alphabetically-first field path is returned.

## Global limits

- **Payload size:** capped at `rcon.max_payload_bytes` (default 65536).
- **Currency ceiling:** `givecredits`, `givepixels`, `givepoints`, `takecredits`, `takepoints` amounts are
  additionally capped at `rcon.grant.max_amount` (default 1,000,000). Exceeding it
  returns `"<field> exceeds rcon grant ceiling"`.

---

## Commands

Legend for **Field** column: `type name` — `constraint`. `*` marks a required
field (must be present and pass validation); others are optional with the default
shown.

### Economy & currency

#### `givecredits` — grant credits
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int credits` * | > 0, ≤ grant ceiling |

Grants to online or offline users; offline grants go through the economy ledger
and return `message: "offline"`. `USER_NOT_FOUND` if the user does not exist.
`givepixels` and `givepoints` work and answer the same way.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid credits"` / `"credits exceeds rcon grant ceiling"` | Refused payload (`pixels` / `points` for the other two; `givepoints` also `"invalid currency type"`). |
| `2` `"user not found"` | No such user. |
| `4` `"economy ledger failed"` | Database failure for an offline user; nothing was given. |

For a game reward in any currency use `givepoints` with the currency type, e.g.
`{"key":"givepoints","data":{"user_id":1,"points":25,"type":5}}` for 25 diamonds.

#### `givepixels` — grant pixels (duckets)
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int pixels` * | > 0, ≤ grant ceiling |

#### `givepoints` — grant a seasonal/points currency
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int points` * | > 0, ≤ grant ceiling |
| `int type` | ≥ 0 — currency/points type id (default 0) |

#### `takecredits` — remove credits
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int credits` * | > 0, ≤ grant ceiling |

Removes credits from an online or offline user, or refuses and changes nothing.
The economy ledger locks the balance row, checks it covers the amount and writes
the balance and its `logs_economy` line (operation `rcon_credit_take`, reason
`rcon.takecredits`, operation id `rcon:takecredits:<user>:<uuid>`) in one
transaction, so a take is atomic and never goes below zero. An online user's
wallet is debited under the same wallet lock as hotel purchases and they receive
their new balance; `UserCreditsEvent` fires first (a plugin that cancels or
changes it refuses the take, `STATUS_ERROR` `"cancelled by a plugin"`).

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Taken (online / offline). |
| `5` `"insufficient funds"` | The balance does not cover the amount; nothing changed. |
| `2` `"user not found"` | No such user. |
| `1` `"invalid user"` / `"invalid credits"` / `"credits exceeds rcon grant ceiling"` | Refused payload. |
| `4` `"economy ledger failed"` | Database failure; the transaction was rolled back. |

#### `takepoints` — remove a seasonal/points currency
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int points` * | > 0, ≤ grant ceiling |
| `int type` | ≥ 0 — currency/points type id (default 0) |

As `takecredits`, for `users_currency` (`UserPointsEvent`, operation
`rcon_currency_take`, reason `rcon.takepoints`, operation id
`rcon:takepoints:<user>:<type>:<uuid>`); refusals name `points`.

#### `sendgift` — deliver a catalog item as a gift
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int itemid` * | > 0 — catalog item id |
| `String message` | gift note (default `""`) |

The gift's content and its wrapper are written in one transaction (both or
neither). An online user gets the gift in the open inventory at once (also one who
logged in while it was written); an offline user finds it at the next login.

| Answer | Meaning |
| ------ | ------- |
| `0` `commands.succes.cmd_gift` text | Gift sent (online or offline). |
| `1` `commands.error.cmd_gift.*` text / `"invalid currency"` | Refused payload, unknown or ungiftable item. |
| `1` `"gift could not be given"` | A row was refused (e.g. the web-api box limit); nothing was written. |
| `2` `commands.error.cmd_gift.user_not_found` text | No such user. |
| `4` `"gift configuration unavailable"` | The hotel has no gift wrapping furni. |
| `4` `"failed to create gift"` | Database failure; the transaction was rolled back. |

#### `givefurni` — put furni straight into the inventory
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int itemid` | > 0 — base item id (`items_base.id`); used when given |
| `String item_name` | ≤ 255 — furni classname (`items_base.item_name`), when no `itemid` is given |
| `int amount` | > 0, ≤ `rcon.givefurni.max_amount` (default 100); default `1` |

For game rewards from the CMS. Works for online and offline users: the copies
are written to `items` in one transaction (all or none). An online user gets them
in the open inventory at once; an offline user finds them at the next login.
Only floor and wall furni can be given (no effects, badges, bots, pets or club).
No gift wrapper: use `sendgift` for that.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid item"` / `"invalid amount"` / `"amount exceeds rcon grant ceiling"` | Refused payload. |
| `1` `"item not found"` / `"item is not furni"` | No such base item, or not a floor / wall furni (a pet `a0 pet…` or bot `bot_…` offer item is not furni either). |
| `1` `"furni could not be given"` | A copy was refused (e.g. the web-api box limit); nothing was given. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give furni"` | Database failure; the transaction was rolled back. |

Example: `{"key":"givefurni","data":{"user_id":1,"item_name":"throne","amount":2}}`

#### `givebadgedisplay` — give a badge display furni with a badge in it
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String badge` * | badge code shown in the display, letters, digits and `_`, up to 32 |
| `int itemid` | > 0 — the badge display's base item id; or leave it out and give `item_name` |
| `String item_name` | the badge display's classname (`items_base.item_name`), when no `itemid` is given |

For game rewards from the CMS. Puts one badge display furni (a furni whose
interaction is `badge_display`) into the inventory of an online or offline user,
engraved as the shop engraves it: owner name, today's date and the badge. The
user need not own the badge.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid badge"` / `"invalid item"` | Refused payload. |
| `1` `"item not found"` / `"item is not a badge display"` | No such furni, or not a badge display. |
| `1` `"badge display could not be given"` | Refused (e.g. the web-api box limit). |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give badge display"` | Database failure. |

Example: `{"key":"givebadgedisplay","data":{"user_id":1,"badge":"ACH_Login5","item_name":"badge_display"}}`

#### `givetrophy` — give an engraved trophy
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String text` | the engraved text (default empty); line breaks allowed |
| `int itemid` | > 0 — the trophy's base item id; or leave it out and give `item_name` |
| `String item_name` | the trophy's classname (`items_base.item_name`), when no `itemid` is given |

For game rewards from the CMS. Puts one trophy (a furni whose interaction is
`trophy`) into the inventory of an online or offline user, engraved as the shop
engraves it: owner name, today's date and the text, word-filtered and cut at
`hotel.trophies.length.max` (default 300).

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid text"` / `"invalid item"` | Refused payload. |
| `1` `"item not found"` / `"item is not a trophy"` | No such furni, or not a trophy. |
| `1` `"trophy could not be given"` | Refused (e.g. the web-api box limit). |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give trophy"` | Database failure. |

Example: `{"key":"givetrophy","data":{"user_id":1,"item_name":"trophy_gold","text":"Winner of the summer race"}}`

#### `givecatalogitem` — give a catalogue offer for free
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int catalog_item_id` * | > 0 — the offer's id (`catalog_items.id`) |
| `int amount` | > 0 — times the offer is given (default `1`) |

For game rewards from the CMS. Gives every furni the offer holds, as many as
buying it `amount` times would (a bundle gives all its furni), straight into the
inventory of an online or offline user, in one transaction (all or none). The
total number of furni is capped at `rcon.givefurni.max_amount` (default 100).
Only offers of plain floor and wall furni can be given: an offer holding a pet,
bot, effect, badge, club or group furni, or a limited edition, is refused (use
`givepet`, `giveeffect`, `givebadge` or `modifysubscription` for those).

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid catalog item"` / `"invalid amount"` / `"amount exceeds rcon grant ceiling"` | Refused payload (or too many furni in total). |
| `1` `"catalog item not found"` / `"catalog item holds no furni"` | No such offer, or it holds nothing. |
| `1` `"limited catalog items cannot be given"` / `"catalog item holds more than furni"` / `"group furni cannot be given"` | An offer this command does not give. |
| `1` `"catalog item could not be given"` | A copy was refused (e.g. the web-api box limit); nothing was given. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give catalog item"` | Database failure; the transaction was rolled back. |

Example: `{"key":"givecatalogitem","data":{"user_id":1,"catalog_item_id":1234}}`

#### `givepet` — put a pet straight into the pet inventory
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int type` * | ≥ 0 — pet type (`pet_actions.pet_type`), e.g. `0` dog, `1` cat, `15` horse |
| `int race` | ≥ 0 — breed (default `0`) |
| `String color` | six hex digits (default `FFFFFF`) |
| `String name` | 3–15 letters or digits, as in the shop (default `Pet`) |

For game rewards from the CMS. Works for online and offline users: an online user
gets the pet in the open pet inventory at once; an offline user finds it at the
next login. The pet inventory limit holds as for a pet bought in the shop.
Monster plants (`16`), gnomes (`26`) and leprechauns (`27`) need more than type,
race and colour and cannot be given here.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid type"` / `"invalid race"` / `"invalid color"` / `"invalid name"` | Refused payload. |
| `1` `"pet type not found"` | The hotel has no pet of that type (`pet_actions`); no type is added. |
| `1` `"pet inventory full"` | The user already has the most pets an inventory holds; nothing was given. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give pet"` | Database failure. |

Example: `{"key":"givepet","data":{"user_id":1,"type":15,"race":3,"name":"Winner"}}`

#### `givepetitem` — give pet furni
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int itemid` | base item id (`items_base.id`); or give `item_name` |
| `String item_name` | classname (`items_base.item_name`), when no `itemid` is given |
| `int amount` | 1 – `rcon.givefurni.max_amount` (default 1) |

For game rewards from the CMS. Only pet furni is given: pet food, drinks, toys,
nests, trees, trampolines, breeding nests, horse obstacles and monster plant
seeds. Other furni is refused; give it with `givefurni`. Works for online and
offline users: an online user gets the items in the open inventory at once; an
offline user finds them at the next login. All copies are given, or none.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid item"` / `"invalid amount"` | Refused payload. |
| `1` `"amount exceeds rcon grant ceiling"` | More than `rcon.givefurni.max_amount` copies. |
| `1` `"item not found"` / `"item is not a pet item"` | No such furni, or it is not pet furni. |
| `1` `"pet item could not be given"` | A copy was refused; nothing was given. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give pet item"` | Database failure. |

Example: `{"key":"givepetitem","data":{"user_id":1,"item_name":"petfood1","amount":5}}`

#### `givebot` — put a bot straight into the bot inventory
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String figure` * | the bot's look, e.g. `hr-100.hd-180-1.ch-210-66.lg-270-82.sh-290-80` |
| `String type` | `generic` (default), `bartender` or `visitor_log` |
| `String name` | up to 15 characters (`hotel.bot.max.namelength`, at most 25; default `Bot`) |
| `String motto` | up to 100 characters (default empty) |
| `String gender` | `M` (default) or `F` |

For game rewards from the CMS. Works for online and offline users: an online user
gets the bot in the open bot inventory at once; an offline user finds it at the
next login. The bot inventory limit holds as for a bot bought in the shop. Frank
is not given here: placing him needs a permission the shop checks.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid type"` / `"invalid figure"` / `"invalid name"` / `"invalid motto"` / `"invalid gender"` | Refused payload. |
| `1` `"bot inventory full"` | The user already has the most bots an inventory holds; nothing was given. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give bot"` | Database failure. |

Example: `{"key":"givebot","data":{"user_id":1,"figure":"hr-100.hd-180-1.ch-210-66.lg-270-82.sh-290-80","name":"Winner"}}`

#### `giveeffect` — give an avatar effect
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int effect_id` * | > 0 — avatar effect id |
| `int duration` | ≥ 0 — seconds one copy lasts once switched on; `0` = permanent (default `86400`, one day) |
| `int amount` | 1–100 — copies stacked, as buying it that many times (default `1`) |

For game rewards from the CMS. Works for online and offline users: an online user
gets it in the effects list at once; an offline user finds it at the next login.
A permanent effect stays permanent when timed copies are added later. All copies
are given, or none (a `4` answer gave nothing, so it is safe to retry).

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid effect"` / `"invalid duration"` / `"invalid amount"` / `"amount exceeds rcon grant ceiling"` | Refused payload. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give effect"` | Database failure. |

Example: `{"key":"giveeffect","data":{"user_id":1,"effect_id":4,"duration":0}}`

#### `giveroom` — give a copy of a template room
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int room_id` * | > 0 — the template room to copy |

For game rewards from the CMS. The user gets a new room of their own, copied from
the template as `:copyroom` copies it: settings, furni with their state, wired
(pointing at the copied furni), floor plan, word filter and bots. Limited furni,
rights, bans, the group and the score stay behind. Works for online and offline
users, in one transaction; both are held to their room limit, as when buying a
room bundle (for an offline user: the rooms they own, Habbo Club and rank read
from the database). Use a template room the hotel keeps for this: every copy
creates its furni anew.

| Answer | Meaning |
| ------ | ------- |
| `0` `"<room id>"` / `0` `"offline:<room id>"` | Given (online / offline); the message holds the new room's id. |
| `1` `"invalid user"` / `"invalid room"` | Refused payload. |
| `1` `"room limit reached"` | The user (online or offline) has as many rooms as they may; nothing was given. |
| `2` `"user not found"` | No such user. |
| `3` `"room not found"` | No room with that id. |
| `4` `"failed to give room"` | Database failure; the copy was rolled back. |

Example: `{"key":"giveroom","data":{"user_id":1,"room_id":42}}`

#### `givegroupmembership` — make a user a member of a group
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int group_id` * | > 0 — the group (guild) id |
| `boolean admin` | also make them a group admin (default `false`); an existing member is promoted |

For game rewards from the CMS. Works for online and offline users, as if a group
admin accepted them: a closed or exclusive group lets them in and a pending
request is accepted. A user the group blocked stays out, and the hotel's limits
hold (100 groups per user, 50000 members per group). An online user standing in
the group's room gets the new group info and rights at once.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid group"` | Refused payload. |
| `1` `"group not found"` | No group with that id. |
| `1` `"already a member"` / `"user is blocked from this group"` | Nothing to give, or the group blocked the user; nothing changed. |
| `1` `"user is in too many groups"` / `"group is full"` | A hotel limit; nothing changed. |
| `1` `"membership changed meanwhile, try again"` | The user's row changed while this ran; nothing changed. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give group membership"` | Database failure. |

Example: `{"key":"givegroupmembership","data":{"user_id":1,"group_id":12,"admin":false}}`

#### `giveroomrights` — give a user rights in a room
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int room_id` * | > 0 |

For game rewards from the CMS. Gives the user rights in the room as the room owner
gives them (move, place and pick up furni there). Works for online and offline
users; a user in the room gets the rights at once, and the room's rights list
updates for who has it open.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid room"` | Refused payload. |
| `1` `"user owns the room"` / `"user already has rights"` | Nothing to give; nothing changed. |
| `2` `"user not found"` | No such user. |
| `3` `"room not found"` | No room with that id. |

Example: `{"key":"giveroomrights","data":{"user_id":1,"room_id":42}}`

#### `giveroomad` — give a room ad (room event)
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 — must own the room or have rights in it |
| `int room_id` * | > 0 |
| `String title` * | 1–64 characters, word-filtered |
| `String description` | up to 64 characters, word-filtered (default empty) |
| `int category_id` | a navigator event category id (default `1`) |
| `int amount` | 1–12 ads of two hours each (default `1`) |

For game rewards from the CMS. Starts a room ad as if the user bought it in the
shop: it shows in the navigator and in the room. A room that already runs an ad
gets the extra time and keeps its title. Works for online and offline users; an
online user also gets the room ad badge (`RADZZ`) and their friends hear of a new
event.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid room"` / `"invalid title"` / `"invalid description"` / `"invalid category"` / `"invalid amount"` / `"amount exceeds rcon grant ceiling"` | Refused payload. |
| `1` `"user has no rights in the room"` | The user neither owns the room nor has rights in it. |
| `2` `"user not found"` | No such user. |
| `3` `"room not found"` | No room with that id. |
| `4` `"failed to give room ad"` | The ad did not start. |

Example: `{"key":"giveroomad","data":{"user_id":1,"room_id":42,"title":"Winner party","amount":2}}`

#### `sendroombundle` — send a room bundle from a catalog page
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int catalog_page` * | > 0 — catalog page id of a room bundle page (layout `room_bundle`) |

Copies the bundle's room (furni, custom model and bots) to the user, for online and
offline users, in one transaction. Both are held to their room limit, as when
buying the bundle in the shop (for an offline user: the rooms they own, Habbo Club
and rank read from the database).

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid catalog page"` | Refused payload. |
| `1` `"not a room bundle page"` | No catalog page with that id, or it is not a room bundle. |
| `1` `"room bundle could not be given (room limit?)"` | Room limit reached (online or offline user); nothing was given. |
| `1` `"room bundle could not be given"` | The bundle's room does not exist; nothing was given. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give room bundle"` | Database failure (also when the room limit could not be read); nothing was given. |

Example: `{"key":"sendroombundle","data":{"user_id":1,"catalog_page":42}}`

#### `giveuserclothing` — unlock a clothing item
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int clothing_id` * | > 0 — `catalog_clothing.id` |

Works for online and offline users (a clothing item already owned is kept as is).
An online user gets the clothing in the wardrobe at once with the "figure set
redeemed" bubble, and can save a look with it straight away; an offline user has
it at the next login.

| Answer | Meaning |
| ------ | ------- |
| `0` `"granted clothing"` | Given (or already owned). |
| `1` `"invalid user or clothing"` / `"clothing not found"` | Refused payload, or no such `catalog_clothing` row. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to grant clothing"` | Database failure (also while checking the user or the clothing). |

Example: `{"key":"giveuserclothing","data":{"user_id":1,"clothing_id":12}}`

#### `modifysubscription` — add/remove a subscription (e.g. HABBO_CLUB)
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String type` * | non-blank, ≤ 64, `[A-Za-z0-9_]+` — e.g. `HABBO_CLUB` |
| `String action` * | non-blank, ≤ 16, one of `add`/`remove`/`a`/`r`/`+`/`-` (case-insensitive) |
| `int duration` | seconds to add/remove; `-1` removes the subscription entirely (default `-1`) |

Works for online and offline users. Adding extends a running subscription or starts
a new one. One call adds at most `rcon.subscription.max_duration_seconds` (default
31,536,000, one year); more is refused with `"duration must be between 1 and … seconds"`.

| Answer | Meaning |
| ------ | ------- |
| `0` `"Successfully added …"` / `"Successfully removed …"` | Done. |
| `1` `"… is not a valid subscription type"` / `"duration must be between …"` / `"Invalid action specified. …"` | Refused payload. |
| `1` `"… does not have the … subscription"` | Nothing to remove. |
| `2` `"User not found"` | No such user. |
| `4` `"failed to add subscription"` | Nothing was added (a database failure, or a plugin cancelled it). |
| `4` `"Exception occurred"` | Unexpected failure. |

Give HC for 31 days (a game reward):
`{"key":"modifysubscription","data":{"user_id":1,"type":"HABBO_CLUB","action":"add","duration":2678400}}`

### Users & profile

#### `updateuser` — update account/profile flags and reload the user
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int achievement_score` | ≥ 0 (default 0) |
| `int block_following` | `-1`/`0`/`1`; `-1` = leave unchanged (default `-1`) |
| `int block_friendrequests` | `-1`/`0`/`1` (default `-1`) |
| `int block_roominvites` | `-1`/`0`/`1` (default `-1`) |
| `int old_chat` | `-1`/`0`/`1` (default `-1`) |
| `int block_camera_follow` | `-1`/`0`/`1` (default `-1`) |
| `String look` | figure string, bounded length (default `""`) |
| `boolean strip_unredeemed_clothing` | default `false` |

Works for online and offline users. An online user sees the changes at once; for
an offline user the score, settings and look are written to the database.

#### `setmotto` — set a user's motto
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String motto` * | non-null, ≤ 127 |

#### `setrank` — set a user's rank
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int rank` * | > 0 — rank id |

#### `changeusername` — allow/deny a username change for a user
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `boolean canChange` | grant the user a username change |

#### `givebadge` — award a badge
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String badge` * | non-blank, ≤ 512 — a badge code, or codes separated by `;`; each 1–32 letters, digits, `_` or `-` |

Works for online and offline users. An online user gets the badge at once; an
offline user finds it at the next login. A badge the user already owns is
skipped; the others are still given. An offline grant is written all or none.
When the call gives several badges, the answer has one line per badge, separated
by `\r`.

| Answer | Meaning |
| ------ | ------- |
| `0` `"Given <badge> to <user>!"` | Given (`commands.succes.cmd_badge.given`). |
| `1` `"… already owns <badge> …"` | Already owned; nothing changed for that badge (`commands.error.cmd_badge.already_owned` / `already_owns`). |
| `1` `"invalid badge"` | An empty, too long or malformed code; nothing was given. |
| `2` `"invalid user"` / `"user not found"` | No such user. |
| `4` `"failed to give badge"` | Database failure; offline, nothing was given. |

Example: `{"key":"givebadge","data":{"user_id":1,"badge":"ACH_Login1"}}`

#### `giveachievement` — bring an achievement up to a level
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int achievement_id` | > 0 — the achievement's id; or leave it out and give `achievement` |
| `String achievement` | the achievement's name, e.g. `RoomEntry` (used when `achievement_id` is left out) |
| `int level` | the level to reach; left out or `0` = the next level |

For game rewards from the CMS. Adds just the progress the level is missing,
through the hotel's own achievement progress, so the badge, achievement score and
level reward come as if the user earned them. An online user gets them at once;
an offline user at the next login. Disabled achievements are refused.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid achievement"` / `"invalid level"` | Refused payload. |
| `1` `"achievement not found"` / `"achievement is disabled"` | No such achievement, or one the hotel never progresses. |
| `1` `"level not found"` / `"achievement already completed"` / `"level already reached"` | Nothing to give; nothing changed. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give achievement"` | Database failure; nothing was given. |

Example: `{"key":"giveachievement","data":{"user_id":1,"achievement":"RoomEntry","level":3}}`

#### `giveachievementscore` — add achievement score
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int amount` * | 1 – `rcon.giveachievementscore.max_amount` (default 10,000) |

For game rewards from the CMS. Adds score as the wired "give experience" effect
does, without progressing an achievement (use `giveachievement` for that). Works
for online and offline users: an online user sees the new score at once, it is
saved straight away and the earnings center is told; an offline user has it at
the next login. The score stops at 2,147,483,647. To lower a score, use
`updateuser`.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid amount"` / `"amount exceeds rcon grant ceiling"` | Refused payload. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give achievement score"` | Database failure. |

Example: `{"key":"giveachievementscore","data":{"user_id":1,"amount":250}}`

#### `givechatstyle` — unlock a purchasable chat bubble style
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int style_id` * | > 0, a style a catalog offer sells (`chat_bubbles.type` with `catalog_item_id > 0`) |

Unlocks the chat bubble style exactly as buying its catalog offer does: a row in `users_chat_styles`, and an online user's style selector shows it at once. Works offline; the style is there at the next login. Only purchasable styles can be owned: free, HC-only and permission styles are refused as unknown.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid chat style"` | Bad payload. |
| `1` `"unknown chat style"` | No catalog offer sells this style. |
| `1` `"chat style already owned"` | The user already has it; nothing changed. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give chat style"` | Database error; nothing was given. |

Example: `{"key":"givechatstyle","data":{"user_id":7,"style_id":40}}`

#### `givenickicon` — give a nickname icon
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String icon_key` * | ≤ 64, `[a-z0-9_-]{1,50}` after trimming, lower-casing and dropping `.gif`; an enabled `custom_nick_icons_catalog.icon_key` |

Gives the nickname icon as buying it in game leaves it: owned, not yet worn, at no cost. An online user's icon list refreshes at once; an offline user has it at the next login. Unknown, disabled and already-owned icons are refused.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid nick icon"` | Bad payload. |
| `1` `"unknown nick icon"` / `"nick icon is disabled"` | Not in the catalog, or switched off there. |
| `1` `"nick icon already owned"` | The user already has it; nothing changed. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give nick icon"` | Database error; nothing was given. |

Example: `{"key":"givenickicon","data":{"user_id":7,"icon_key":"star"}}`

#### `givecollectible` — mint a collectible
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String product_code` * | `collectible_products.product_code`: 1-64 chars of `[A-Za-z0-9_.:-]` |

Mints the product's next serial to the user (one token per call) through the hotel's own mint, as `:givecollectible`
does, so serials, the mint limit and the collector score stay right. An online user gets what a purchase gives (the
furni, badge or effect, the inventory update, the new collector score); an offline user gets the token and its
furni, badge or effect at the next login (with `hotel.collectibles.deliver_items` on, as for a purchase; a badge
already owned or an effect already owned for good is not given twice). Needs `hotel.collectibles.enabled`; unknown and sold-out products are refused.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `0` `"offline, item failed"` | The token was given to an offline user, but writing its furni, badge or effect failed (logged). Do not retry: that would mint a second serial. |
| `1` `"invalid user"` / `"invalid product"` | Bad payload. |
| `1` `"collectibles are disabled"` | `hotel.collectibles.enabled` is off. |
| `1` `"unknown collectible"` / `"collectible sold out"` | No such product, or its mint limit is reached. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give collectible"` | Database error; nothing was given. |

Example: `{"key":"givecollectible","data":{"user_id":1,"product_code":"nft_dragon_01"}}`

#### `givetemporaryrank` — give a rank for a limited time
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int rank` * | > 0 — rank id, ≤ `rcon.givetemporaryrank.max_rank` (default 2) |
| `int duration` * | seconds, > 0, ≤ 31536000 (a year) |

Gives the rank like `:perm rank` and housekeeping do: when the time is up the user gets their rank from before back,
online or offline. An online user is refreshed at once (badge, effect, permissions, perks). The rank is capped by
`rcon.givetemporaryrank.max_rank` (default 2, no staff rank); users whose own rank is above that, or who already have
the rank or a higher one, are refused. Giving the rank that is already running for the user adds the time to it.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid rank"` / `"invalid duration"` | Bad payload or unknown rank. |
| `1` `"rank exceeds rcon ceiling"` / `"duration exceeds rcon grant ceiling"` | Over the ceiling. |
| `1` `"user rank exceeds rcon ceiling"` / `"user already has this rank"` | The user may not get it. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give temporary rank"` | Database error; the rank and timer are unchanged. |

Example: `{"key":"givetemporaryrank","data":{"user_id":1,"rank":2,"duration":2592000}}`

#### `giverecipe` — unlock a secret crafting recipe
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int recipe_id` | recipe id (`crafting_recipes.id`); or give `recipe_name` |
| `String recipe_name` | product name (`crafting_recipes.product_name`), when no `recipe_id` is given |

For game rewards from the CMS. Unlocks an enabled secret recipe as crafting it
the first time does: the altar lists it from then on. Works for online and
offline users; nothing is sent to the client, the altar asks for its recipes
when opened. Recipes that are disabled, not secret or already unlocked are refused.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid recipe"` | Refused payload. |
| `1` `"recipe not found"` / `"recipe is not secret"` | No such enabled recipe, or every user already sees it. |
| `1` `"recipe already unlocked"` | The user has it already. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give recipe"` | Database failure. |

Example: `{"key":"giverecipe","data":{"user_id":1,"recipe_name":"xmas_c20_sled"}}`

#### `givemarketplacetokens` — add marketplace selling tokens
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int amount` * | 1 – `rcon.givemarketplacetokens.max_amount` (default 1,000) |

For game rewards from the CMS. Adds selling tokens as buying a batch does,
without charging credits. Also given while `marketplace.tokens.enabled` is off:
offers are free then, and the tokens wait until tokens are switched on. Works for online and offline users alike: the
client reads the balance each time it starts an offer. The balance stops at
2,147,483,647.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid amount"` / `"amount exceeds rcon grant ceiling"` | Refused payload. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give marketplace tokens"` | Database failure. |

Example: `{"key":"givemarketplacetokens","data":{"user_id":1,"amount":5}}`

#### `giverewardtrackpoints` — add reward track points
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String track_id` | ≤ 64 — `reward_tracks.id`; left out or empty, the first active track |
| `int amount` * | 1 – `rcon.giverewardtrackpoints.max_amount` (default 1,000,000) |

For game rewards from the CMS. Adds points through the reward track manager as
`:rewardpoints` does, so every prize up to the new total can be claimed as if
earned in game. Works for online and offline users: an online user's reward
track window shows the new total at once, an offline user has it at the next
login. Unknown, disabled and ended tracks are refused; the total stops at
2,147,483,647.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid track"` / `"invalid amount"` / `"amount exceeds rcon grant ceiling"` | Refused payload. |
| `1` `"unknown track"` / `"track is not active"` / `"no active reward track"` | No such enabled track, it is not running now, or none is named and none is running. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give reward track points"` | Database failure. |

Example: `{"key":"giverewardtrackpoints","data":{"user_id":1,"track_id":"season_1","amount":500}}`

#### `givewheelspins` — give fortune wheel spins
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int amount` * | 1 – `rcon.givewheelspins.max_amount` (default 1,000) |

For game rewards from the CMS. Gives extra fortune wheel spins, the ones a "spin"
prize or a purchase adds: they keep until used, unlike the daily free spins.
Works for online and offline users; an online user's wheel shows the new balance
at once. A user's extra spins stop at 10,000, and the command is refused while
`wheel.enabled` is 0.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid amount"` / `"amount exceeds rcon grant ceiling"` | Refused payload. |
| `1` `"wheel is disabled"` | The fortune wheel is turned off. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give wheel spins"` | Database failure. |

Example: `{"key":"givewheelspins","data":{"user_id":1,"amount":3}}`

#### `giveprefix` — give a prefix from the prefix shop
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int prefix_id` * | > 0 — `custom_prefixes_catalog.id`, enabled |

Gives the user a shop prefix as the shop stores it (same look, same row), without charging them and without switching it on. The shop's rules apply: no offer whose text holds a `custom_prefix_blacklist` word, once per user, and within `custom_prefix_settings.max_prefixes` (default 60); there is no rank check, as for a prefix staff hand out. An online user gets the new prefix and their list at once; an offline user has it at the next login. Free-text prefixes cannot be given.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `1` `"invalid prefix"` | Bad payload. |
| `1` `"prefix not available"` | No enabled shop prefix with that id, or its text is reserved. |
| `1` `"prefix already owned"` | The user already has this shop prefix. |
| `1` `"prefix limit reached"` | The user owns `max_prefixes` prefixes. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give prefix"` | Database error; nothing was given. |

Example: `{"key":"giveprefix","data":{"user_id":7,"prefix_id":3}}`

#### `givehabbicon` — give a habbicon
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int habbicon_id` * | > 0 — `habbicons.id` |

Gives the user a habbicon the way the reward track hands one out as a prize: it becomes owned and new at no cost, and a collection it completes offers its reward to claim. An online user's habbicon list updates at once; an offline user has it at the next login.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `1` `"invalid habbicon"` | Bad payload. |
| `1` `"habbicon not found"` | No habbicon with that id. |
| `1` `"habbicon already owned"` | The user already has (or has collected) it. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give habbicon"` | Database error; nothing was given. |

Example: `{"key":"givehabbicon","data":{"user_id":7,"habbicon_id":12}}`

#### `givewiredreward` — give the prize of a wired reward box
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int wired_item_id` * | > 0 — item id of a placed wired reward box (`wf_act_give_reward`) |

For game rewards from the CMS. Gives the user the box's prize as if the box fired
for them: the box's limit, how often one user may win, unique prizes and the
chance of each prize all hold, and the user gets the box's own pop-up. The user
must be online; the box's room is loaded when it is not.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` | Given. |
| `1` `"invalid user"` / `"invalid wired item"` | Refused payload. |
| `1` `"user is offline"` | The user exists but is not online; nothing was given. |
| `1` `"wired reward box not found"` / `"wired reward box has no prizes"` | No placed wired reward box with that id, or it holds nothing. |
| `1` `"no reward given"` | The box gave nothing (limit reached, already won, unlucky, ...); the user saw why. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give wired reward"` | Database failure. |

Example: `{"key":"givewiredreward","data":{"user_id":1,"wired_item_id":98765}}`

#### `progressachievement` — add achievement progress
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int achievement_id` * | > 0 |
| `int progress` * | > 0 – `rcon.achievement.max_progress` (default 10,000) |

Works for online and offline users. An online user gets the progress at once; for
an offline user it is queued and applied, with its badges and rewards, at the next
login.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"progress must be between 1 and …"` | More than `rcon.achievement.max_progress`. |
| `1` `""` | No achievement with that id. |
| `2` `""` | No such user. |
| `4` `"failed to progress achievement"` | The offline progress could not be stored. |

Example: `{"key":"progressachievement","data":{"user_id":1,"achievement_id":12,"progress":5}}`

#### `giverespect` — adjust respect counters
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int respect_given` | 0 – `rcon.grant.max_amount`, added to the respects the user has given (default 0) |
| `int respect_received` | 0 – `rcon.grant.max_amount`, added to the respects the user has received (default 0) |
| `int daily_respects` | 0 – `rcon.grant.max_amount`, added to the respects the user can still give today (default 0) |

At least one amount must be above 0. Works for online and offline users: an
online user sees the new counts at once and they are saved straight away; an
offline user has them at the next login. A counter stops at 2,147,483,647.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Given (online / offline). |
| `1` `"invalid user"` / `"invalid respect_given"` / … / `"no respect grant provided"` | Refused payload. |
| `1` `"… exceeds rcon grant ceiling"` | An amount above `rcon.grant.max_amount`. |
| `2` `"user not found"` | No such user. |
| `4` `"failed to give respect"` | Database failure. |

Example: `{"key":"giverespect","data":{"user_id":1,"respect_received":5,"daily_respects":3}}`

### Moderation

#### `muteuser` — mute a user
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int duration` * | ≥ 0 — seconds |

#### `disconnect` — force-disconnect a user
| Field | Constraint |
| ----- | ---------- |
| `int user_id` | target by id (default `-1`) |
| `String username` | or target by username |

Provide `user_id` **or** `username`.

#### `modticket` — open a moderation ticket
| Field | Constraint |
| ----- | ---------- |
| `int sender_id` * | > 0 |
| `String sender_username` * | non-blank, ≤ 64 |
| `int reported_id` * | > 0 |
| `String reported_username` * | non-blank, ≤ 64 |
| `int reported_room_id` | ≥ 0 (default 0) |
| `String message` * | non-blank, ≤ 4096 |

#### `executecommand` — run an in-game command as a user
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String command` * | non-blank, ≤ 512 |

> **High privilege.** Runs an arbitrary chat command with the target user's
> permissions. On the HTTP API this should require a dedicated scope and be
> excluded from general-purpose CMS keys.

### Alerts & messaging

#### `alertuser` — send a plain alert to one user
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String message` * | non-blank, ≤ 4096 |

#### `hotelalert` — broadcast a plain alert to the whole hotel
| Field | Constraint |
| ----- | ---------- |
| `String message` * | non-blank, ≤ 4096 |
| `String url` | optional link, ≤ 2048 (default `""`) |

#### `imagealertuser` — rich (bubble/image) alert to one user
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `String bubble_key` * | non-blank, ≤ 64 |
| `String message` | ≤ 4096 (default `""`) |
| `String url` | ≤ 2048 (default `""`) |
| `String url_message` | ≤ 256 (default `""`) |
| `String title` | ≤ 256 (default `""`) |
| `String display_type` | ≤ 32 (default `""`) |
| `String image` | ≤ 2048 (default `""`) |

#### `imagehotelalert` — rich (bubble/image) alert to the whole hotel
| Field | Constraint |
| ----- | ---------- |
| `String bubble_key` * | non-blank, ≤ 64 |
| `String message` | ≤ 4096 (default `""`) |
| `String url` | ≤ 2048 (default `""`) |
| `String url_message` | ≤ 256 (default `""`) |
| `String title` | ≤ 256 (default `""`) |
| `String display_type` | ≤ 32 (default `""`) |
| `String image` | ≤ 2048 (default `""`) |

#### `staffalert` — send an alert to online staff
| Field | Constraint |
| ----- | ---------- |
| `String message` * | non-blank, ≤ 4096 |

#### `talkuser` — make a user "say" a message in their room
| Field | Constraint |
| ----- | ---------- |
| `String type` * | non-blank, ≤ 16 — e.g. `say`/`shout`/`whisper` |
| `int user_id` * | > 0 |
| `int bubble_id` | chat bubble id (default `-1`) |
| `String message` * | non-blank, ≤ 512 |

### Social & rooms

#### `friendrequest` — create a friend request between two users
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int target_id` * | > 0 |

Works for online and offline users. An online target sees the request at once; an
offline target finds it in the messenger at the next login. A request that already
exists is not sent twice.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Sent (target online / offline). |
| `1` `"cannot friend self"` | Both ids are the same. |
| `2` `"user not found"` | One of the users does not exist. |

#### `ignoreuser` — make one user ignore another
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int target_id` * | > 0 |

Works for online and offline users; an offline user has the ignore at the next
login. Staff with `acc_unignorable` cannot be ignored (unless
`hotel.allow.ignore.staffs` is on), as in the hotel.

| Answer | Meaning |
| ------ | ------- |
| `0` `""` / `0` `"offline"` | Ignored (user online / offline). |
| `1` `"cannot ignore self"` | Both ids are the same. |
| `1` `"user cannot be ignored"` | The target is staff that may not be ignored. |
| `2` `"user not found"` | One of the users does not exist. |
| `4` `"failed to ignore user"` | Database failure (offline user). |

#### `stalkuser` — make one user follow (stalk) another
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int follow_id` * | > 0 |

#### `forwarduser` — teleport a user into a room
| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 |
| `int room_id` * | > 0 |

#### `changeroomowner` — reassign room ownership
| Field | Constraint |
| ----- | ---------- |
| `int room_id` * | > 0 |
| `int user_id` * | > 0 — new owner |
| `String username` | new owner username |

### Cache / data reloads

These reload server-side data after the CMS changes it in the database. Their
`data` object is **empty** (`{}`).

| Key | Effect |
| --- | ------ |
| `updatecatalog` | Reload the catalog. |
| `updateitems` | Reload item (furni) definitions. |
| `updatewordfilter` | Reload the word filter. |
| `updatewheel` | Reload the "wheel of fortune" / lucky wheel config. |
| `updatesoundboard` | Reload soundboard data. |
| `reloadcontent` | Reload one kind of content (`target`), as the matching `:update_*` command does. See [rcon-housekeeping.md](rcon-housekeeping.md). |

### Livecam (group `livecam`)

`livecamticket` gives a signed-in CMS user a one-time ticket for the hotel livecam
(read-only viewers of the rooms in `livecam_rooms`, one room at a time,
`hotel.livecam.rotate.seconds` each). It fails while `hotel.livecam.enabled` is off,
or when the user (5) or the hotel (2000) has too many tickets waiting.

| Field | Constraint |
| ----- | ---------- |
| `int user_id` * | > 0 — the signed-in CMS user |

On success `message` is JSON: `{"ticket": "livecam.…"}`. The viewer page logs in
with it as its login ticket within `hotel.livecam.ticket.ttl.seconds`; it works
once. A livecam connection never logs a user in: it may only watch the room on
air, sees names but chat as gibberish, and never whispers.

### Housekeeping (group `housekeeping`) and bans

`housekeeping` runs the in-game housekeeping panel's actions (`data.action`),
`banuser` / `unbanuser` (group `moderation`) ban and unban as the system operator.
They are root-level: no rank checks apply, so scope them only to fully trusted
keys. Their fields, replies and error keys are in
[rcon-housekeeping.md](rcon-housekeeping.md).

---

## Load-testing commands (not for CMS)

These are registered **only** when Polaris stress controls are enabled
(`stress.enabled`) and exist for load testing, not CMS operations:

| Key | Data | Purpose |
| --- | ---- | ------- |
| `stressstart` | `room_id`*, optional `profile`, `bots`, `items`, `rollers`, `wired_stacks`, `wired_events_per_second`, `item_id`, `chat_per_second`, `duration_seconds`, `seed`, `movement` | Start a bounded synthetic load scenario in a room. |
| `stressstatus` | `room_id`* | Query a running scenario. |
| `stressstop` | `room_id`* | Stop a scenario. |

The optional profile presets are intentionally bounded and never run automatically:

| Profile | Bots | Items | Rollers | Wired stacks | Wired/s | Chat/s | Duration |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| `small` | 25 | 500 | 25 | 25 | 5 | 20 | 60 s |
| `medium` | 100 | 2,500 | 100 | 100 | 20 | 100 | 120 s |
| `large` | 300 | 10,000 | 500 | 500 | 50 | 300 | 180 s |

Set `runtime.operational.profile` to `small`, `medium`, or `large` to select
conservative persistence sizing. The default `custom` value preserves the
existing adaptive behavior. Explicit positive values in
`persistence.executor.threads` and `db.persistence.queue.capacity` always take
precedence. A zero queue capacity selects the profile default. `stress.enabled`
remains off by default, and a load
scenario still requires a manual allowlisted RCON request.

They are documented for completeness; a CMS API key should never be granted a
scope that includes them.
