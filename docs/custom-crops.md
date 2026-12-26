# Custom crops in Satisfying Harvest 1.1

Start with the vanilla block state shown in F3. Record the block ID and property
values before and after a successful pick. Test an immature plant as well. If a
normal crop already works, it needs no configuration.

## Block tags

These are block tags, not item tags. Use a data pack for the exact game version
on the world or server. Its tags reach clients through normal synchronization.
The server does not need Satisfying Harvest. For a pack that only changes your
own client, use the JSON rules below.

| Tag | Effect |
| --- | --- |
| `satisfyingharvest:crops` | Recognize the block and infer growth if possible. |
| `satisfyingharvest:static_crops` | Keep terrain rendering for custom models. Event particles remain eligible. |
| `satisfyingharvest:fruits` | Keep the fruit static and notify neighbouring stems. |
| `satisfyingharvest:stems` | Let stems react to nearby fruit changes. |

### Data pack

For Minecraft 1.21.1 put this in `pack.mcmeta` at the root of the pack.
Use the appropriate pack metadata for other Minecraft releases.

```json
{"pack":{"pack_format":48,"description":"Field pack crop tags"}}
```

Create `data/satisfyingharvest/tags/block/static_crops.json`. This example leaves
a custom trellis with its original renderer. The entry may be absent.

```json
{"replace":false,"values":[{"id":"example:trellis","required":false}]}
```

Replace example IDs throughout with actual blocks. Install the pack in the
world's `datapacks` directory and run `/reload` with permission. Check the client
after the terrain rebuild. F8 reloads client configuration, not data packs.

### KubeJS

In `kubejs/server_scripts/field_tags.js` on versions with
[ServerEvents.tags](https://kubejs.com/wiki/tutorials/tags), add a crop and
opt its custom model out of vertex animation.

```js
ServerEvents.tags('block', event => {
  event.add('satisfyingharvest:crops', 'example:rice')
  event.add('satisfyingharvest:static_crops', 'example:trellis')
})
```

### CraftTweaker

In `scripts/field_tags.zs` use the [tags loader](https://docs.blamejared.com/1.21/en/zencode/Preprocessors/LoaderPreprocessor/)
on CraftTweaker 1.21.

```zenscript
#loader tags
<tag:block:satisfyingharvest:stems>.addId(<resource:example:vine_stem>);
<tag:block:satisfyingharvest:fruits>.addId(<resource:example:vine_fruit>);
```

Install only the scripting system you already use. The examples describe tag
edits, and neither scripting mod is required for data packs or client rules.

## Client rules

Create `config/satisfyingharvest-crops.json` in the client instance. It is
independent of `satisfyingharvest.properties`. This example assumes a grain with
integer `ripening` from 0 to 9, a two-block plant, and a crop whose last growth
stage uses a different block ID.

```json
[
  {"id":"example:grain","property":"ripening","mature":6,"reset":1,"wind":false},
  {"id":"example:stalk","harvest":false},
  {"id":"example:ear","base":"example:stalk","property":"ripe","mature":true},
  {"id":"example:seedling","growTo":"example:flowering"},
  {"id":"example:flowering","replantTo":"example:seedling","animate":false}
]
```

| Field | Meaning |
| --- | --- |
| `id` | Required unique block ID including the namespace. |
| `property` | Exact state property. Without it the client looks for a known stage name. Without a stage the block counts as mature. |
| `mature` | First ripe value. Defaults to the highest stage for ordinary crops. Use a valid integer, boolean or serialized enum name. Enums use declaration order. |
| `reset` | Exact destination for a same-block harvest. Otherwise a ripe stage must drop below maturity. |
| `harvest` | Set false to suppress harvest detection, including break effects, on this part. |
| `growTo`, `replantTo` | Different block IDs for confirmed growth and picking. Replanting requires a mature source. Give the target a rule too if it is not already recognized. |
| `base` | ID immediately below a different upper block. Use on the upper part. |
| `animate`, `wind` | Default true. Disable motion or just wind. Static tags and model safety checks always apply. Linked parts share the base's wind. |

Select **Reload** in the F8 screen. Invalid fields, duplicate IDs and invalid
stage values reject the whole edit. Look for the rule number in `logs/latest.log`.
Missing optional blocks are logged and skipped. Delete the file and reload to
return to automatic discovery. Explicit Java adapters override rule adapters.
Rules cannot detect a change that exists only in a block entity or server-side
data. Use static rendering for translucent, connected or shader-specific models.
