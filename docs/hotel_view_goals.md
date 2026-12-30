# Hotel view: community goals and the bonus rare

Both widgets only show what the server sends, as in AIR. This page says what makes them move.

## Community goals (`community_goals`)

The goal with `enabled = 1` and `active = 1` is shown. After changing a row by hand, restart the emulator.

### A tiered goal (widget mode `goal`)

- Leave `vote_options` empty. `level_thresholds` are the total scores of the levels, for example `1000,5000,20000`.
- `contribution_source` says what counts:
  - empty (default): nothing by itself; a plugin can call `CommunityGoalManager.addContribution(userId, amount)`.
  - `credits`: each credit a player spends in the shop gives them and the community one point. A refunded purchase takes
    its points back. The marketplace, trades and free gifts do not count.

### A vote between two sides (widget modes `vs` and `vsvote`)

- Set `vote_options` to the two option ids the client sends: `1,2`.
- A vote gives the voter one point, once. That hides the vote buttons for good, as in AIR.
- `level_thresholds` are the *leads* in votes that move the needle one step, for example `10,50,200`. The needle leans left
  while option 1 leads and right while option 2 leads. Without thresholds it stays in the middle.
- `contribution_source` is ignored here.
- Every voter has the same score and so shares rank 1. A prize for level 1 in `community_goal_prizes` therefore goes to
  every voter.

## Bonus rare (AIR `BonusRarePromoWidget`)

By default the bar shows the player's balance of `hotelview.promotional.points.type`, and nothing is given.

With `hotelview.promotional.bought_credits.enabled = 1` it works as its text says, one rare for every so many credits bought:

| Setting | Meaning |
|---|---|
| `hotelview.promotional.points` | Credits one rare costs. |
| `hotelview.promotional.reward.name` | `items_base.item_name` of the rare. |
| `hotelview.promotional.reward.id` | Base item id, used only when the name is unknown. |

The hotel cannot see a purchase made on the website, so the website adds a row for it:

```sql
INSERT INTO users_credit_purchases (user_id, credits, source, created_at) VALUES (?, ?, 'shop', UNIX_TIMESTAMP());
```

The row is taken over and removed at the player's next login or hotel view visit, in the same transaction that gives the
furni. What is left over counts for the next rare (`users_bonus_rare`). At most 50 rares are given at once; the rest follow at
the next visit. Without such rows the counter stays at zero. RCON `givecredits` does not count: it is used for gifts and rewards.
