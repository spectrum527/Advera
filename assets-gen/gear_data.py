"""Advera's equipment models, gameplay tags, translations and the chemical pool recipe index."""
PREFIX = "radiant_copper_"
KINDS = {
    "sword": "剑", "pickaxe": "镐", "axe": "斧", "shovel": "锹", "hoe": "锄",
    "helmet": "头盔", "chestplate": "胸甲", "leggings": "护腿", "boots": "靴子",
    "bow": "弓", "crossbow": "弩", "shield": "盾牌", "trident": "三叉戟", "gloves": "手套",
    "spear": "矛", "horse_armor": "马铠", "nautilus_armor": "鹦鹉螺铠",
}
GEAR = [PREFIX + kind for kind in KINDS] + [PREFIX+"ingot", PREFIX+"dust", "ominous_powder"]
HANDHELD = {"sword", "pickaxe", "axe", "shovel", "hoe", "trident", "spear"}


def translations():
    for key in ("block", "fluid", "fluid_type"):
        yield key+".avera.radiant_copper_solution", "曜铜溶液", "Radiant Copper Solution"
    for kind, zh, en in (
        ("radiant_copper_solution_cell", "曜铜溶液单元", "Radiant Copper Solution Cell"),
        ("radiant_copper_solution_bucket", "曜铜溶液桶", "Radiant Copper Solution Bucket"),
        ("radiant_copper_ingot", "曜铜锭", "Radiant Copper Ingot"),
        ("radiant_copper_dust", "曜铜粉", "Radiant Copper Dust"),
        ("ominous_powder", "不祥粉末", "Ominous Powder"),
    ):
        yield "item.avera."+kind, zh, en
    for kind, name in KINDS.items():
        yield "item.avera."+PREFIX+kind, "曜铜"+name, "Radiant Copper "+kind.replace("_", " ").title()
    for key, zh, en in (("defense", "防御", "Defense"), ("ominous", "不祥", "Bad Omen")):
        for bottle, cn, english in (
            ("potion", "", "Potion"), ("splash_potion", "喷溅型", "Splash Potion"),
            ("lingering_potion", "滞留型", "Lingering Potion"), ("tipped_arrow", "", "Arrow")
        ):
            yield f"item.minecraft.{bottle}.effect.avera.{key}", cn+zh+("之箭" if bottle=="tipped_arrow" else "药水"), f"{english} of {en}"


def model(path):
    return {"type": "minecraft:model", "model": f"avera:item/{path}"}


def using(used, idle):
    return {"type": "minecraft:condition", "property": "minecraft:using_item", "on_true": used, "on_false": idle}


def equipment_models(emit, cfg):
    for path in GEAR:
        kind = path.removeprefix(PREFIX)
        base = {"parent": "minecraft:item/handheld" if kind in HANDHELD else "minecraft:item/generated",
                "textures": {"layer0": f"avera:item/{path}"}}
        if path.startswith(PREFIX) and kind != "gloves":
            base["textures"]["layer1"] = f"avera:item/glint/{path}"
        if kind in ("bow", "crossbow"):
            base["parent"] = f"minecraft:item/{kind}"
        states = []
        definition = model(path)
        if kind == "gloves":
            # Resolve the installed resource pack at render time. No Aether assets are redistributed.
            base["textures"] = {"layer0": "aether:item/accessories/iron_gloves"}
            if cfg.is_26x:
                definition["tints"] = [{"type": "minecraft:constant", "value": 0xff543c}]
        if kind in ("bow", "crossbow"):
            for index, threshold in enumerate((0, 0.65, 0.9)):
                states.append((f"_pulling_{index}", {"avera:using": 1, "avera:draw": threshold}))
            idle = model(path)
            if kind == "crossbow":
                states.extend([("_arrow", {"avera:loaded": 1}), ("_rocket", {"avera:loaded": 1, "avera:rocket": 1})])
                idle = {"type": "minecraft:select", "property": "minecraft:charge_type", "fallback": idle,
                        "cases": [{"when": load, "model": model(path+"_"+load)} for load in ("arrow", "rocket")]}
            draw = {"type": "minecraft:range_dispatch",
                    "property": "minecraft:use_duration" if kind == "bow" else "minecraft:crossbow/pull",
                    "fallback": model(path+"_pulling_0"),
                    "entries": [{"threshold": t, "model": model(path+f"_pulling_{i}")}
                                for i, t in enumerate((13, 18) if kind == "bow" else (.65, .90), 1)]}
            definition = using(draw, idle)
        if kind in ("shield", "trident"):
            states.append(("_using", {"avera:using": 1}))
            definition = using(model(path+"_using"), definition)
        for suffix, _ in states:
            state = {**base, "textures": {"layer0": f"avera:item/{path}{suffix}"}}
            if suffix == "_using":
                state["textures"] = base["textures"]
                rotation = [0, 25, 0] if kind == "shield" else [0, -90, 155]
                state["display"] = {"firstperson_"+hand+"hand": {"rotation": rotation, "translation": [0, 2, -2],
                                     "scale": [1.3, 1.3, 1.3]} for hand in ("right", "left")}
            emit(f"models/item/{path}{suffix}.json", state)
        if states and not cfg.is_26x:
            base["overrides"] = [{"predicate": pred, "model": f"avera:item/{path}{suffix}"} for suffix, pred in states]
        emit(f"models/item/{path}.json", base)
        if cfg.is_26x:
            emit(f"items/{path}.json", {"model": definition})
    if cfg.is_26x:
        emit("equipment/radiant_copper.json", {"layers": {
            name: [{"texture": "avera:radiant_copper"}] for name in
            ("humanoid", "humanoid_leggings", "humanoid_baby", "horse_body", "nautilus_body")
        }})


def equipment_tags(emit, cfg):
    def tag(namespace, key, entries):
        emit(f"{namespace}/tags/{cfg.tag_item_dir}/{key}.json", {"replace": False, "values": entries})

    def copper(*kinds):
        return ["avera:"+PREFIX+kind for kind in kinds]

    tag("avera", "radiant_copper_repair", copper("ingot"))
    tag("mhera", "quantum_saber_casings", copper("ingot"))
    tag(cfg.common_ns, "ingots/radiant_copper", copper("ingot"))
    tag(cfg.common_ns, "dusts/radiant_copper", copper("dust"))
    tag("aether", "accessories_gloves", [{"id": "avera:radiant_copper_gloves", "required": False}])
    if cfg.is_forge:
        tag("curios", "aether_gloves", [{"id": "avera:radiant_copper_gloves", "required": False}])
    armor = ("helmet", "chestplate", "leggings", "boots")
    if not cfg.is_1192:
        tag("minecraft", "trimmable_armor", copper(*armor))
    if cfg.is_forge:
        return
    for kind in ("sword", "axe", "pickaxe", "shovel", "hoe"):
        tag("minecraft", kind+"s", copper(kind))
    for kind, slot in zip(armor, ("head", "chest", "leg", "foot")):
        tag("minecraft", slot+"_armor", copper(kind))
    for weapon in ("bow", "crossbow", "trident"):
        tag("minecraft", "enchantable/"+weapon, copper(weapon))
    tag("minecraft", "enchantable/durability", copper("bow", "crossbow", "shield", "trident", *armor))
    if cfg.is_26x:
        tag("minecraft", "spears", copper("spear"))


def reactions(emit):
    solution = "avera:radiant_copper_solution"
    def pool(name, liquids, items, fluid_result, solid, heat="none", ticks=160, power=64):
        emit("chemical_reaction", name, {
            "id": "avera:chemical_reaction/"+name, "heat_tier": heat,
            "fluid_inputs": [{"fluid": fluid, "amount": mb} for fluid, mb in liquids],
            "item_inputs": [{"item": item, "count": 1} for item in items],
            "fluid_outputs": [{"fluid": fluid, "amount": mb} for fluid, mb in fluid_result],
            "item_outputs": [{"item": item, "count": 1} for item in solid],
            "duration": ticks, "duration_ticks": ticks, "fe_per_tick": power,
        })
    pool("radiant_copper_solution", [("mhera:sulfuric_acid", 200), ("avera:unstable_mana", 200)],
         ["minecraft:copper_block"], [(solution, 100)], [], "medium")
    pool("radiant_copper_ingot", [(solution, 200)], ["minecraft:netherite_scrap"], [], ["avera:radiant_copper_ingot"])
    pool("ominous_powder", [("mhera:sodium_hydroxide", 200)],
         ["avera:radiant_copper_dust", "mhera:organic_toxic_powder", "minecraft:fermented_spider_eye"],
         [("minecraft:water", 200)], ["avera:ominous_powder"], ticks=120, power=48)
