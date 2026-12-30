#!/usr/bin/env python3
"""Generate JSON assets, recipes, loot tables, tags and language files."""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src/main/resources"
ASSETS = RES / "assets/mytime"
DATA = RES / "data"

TIERS = range(1, 6)
GENERATORS = [f"generator_tier{t}" for t in TIERS]
WIND_TURBINES = [f"wind_turbine_tier{t}" for t in TIERS]
SOLAR_PANELS = [f"solar_panel_tier{t}" for t in TIERS]
STORAGES = ["energy_storage"] + [f"energy_storage_tier{t}" for t in (2, 3, 4, 5)]
BLOCKS = GENERATORS + WIND_TURBINES + SOLAR_PANELS + STORAGES
BLOCK_ITEMS = BLOCKS
UPGRADE_ITEMS = [f"tier_upgrade_{t}" for t in (2, 3, 4, 5)] + [
    "capacity_upgrade", "efficiency_upgrade", "io_upgrade", "speed_upgrade"
]


def write_json(path: Path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def cube_model(tex, top):
    return {
        "parent": "minecraft:block/cube",
        "textures": {
            "particle": tex,
            "down": top,
            "up": top,
            "north": tex,
            "east": tex,
            "south": tex,
            "west": tex,
        }
    }


def wind_element(x0, y0, z0, x1, y1, z1, side_tex, top_tex, all_side=False):
    faces = {}
    for name in ("down", "up", "north", "south", "west", "east"):
        tex = side_tex if (all_side or name in ("north", "south", "west", "east")) else top_tex
        faces[name] = {"texture": tex, "uv": [0, 0, 16, 16]}
    return {"from": [x0, y0, z0], "to": [x1, y1, z1], "faces": faces}


def rotate_xy_box(box, times):
    """Rotate a rotor box (relative to hub center 8,12) by 90 degrees * times around Z."""
    x0, y0, z0, x1, y1, z1 = box
    for _ in range(times):
        # (dx, dy) -> (-dy, dx) relative to hub center
        nx0, ny0 = -(y1 - 12), (x0 - 8)
        nx1, ny1 = -(y0 - 12), (x1 - 8)
        x0, x1 = 8 + nx0, 8 + nx1
        y0, y1 = 12 + ny0, 12 + ny1
    return (round(x0, 2), round(y0, 2), z0, round(x1, 2), round(y1, 2), z1)


def wind_turbine_model(tier, lit, include_rotor):
    suffix = "_on" if lit else ""
    side = f"mytime:block/wind_turbine_tier{tier}{suffix}"
    top = f"mytime:block/wind_turbine_tier{tier}_top{suffix}"
    textures = {
        "particle": side,
        "side": side,
        "top": top,
    }
    elements = [
        wind_element(4, 0, 4, 12, 2, 12, "side", "top"),
        wind_element(6.5, 2, 6.5, 9.5, 10, 9.5, "side", "top"),
        wind_element(5, 10, 4.5, 11, 14, 10.5, "side", "top"),
        wind_element(6.5, 11, 3.2, 9.5, 13, 4.5, "side", "top"),
    ]
    if include_rotor:
        textures["rotor"] = f"mytime:block/wind_turbine_rotor_tier{tier}"
        # Hub at (8, 12, 12); blades sweep +Y from the hub and are rotated 0/90/180/270 degrees.
        elements.append(wind_element(6.4, 10.4, 10.9, 9.6, 13.6, 13.1, "rotor", "rotor", all_side=True))
        blade_boxes = [
            (-1.5, 13.4, 11.45, 1.5, 18.4, 12.55),
            (-1.1, 18.4, 11.55, 1.1, 23.8, 12.45),
        ]
        for i in range(4):
            for b in blade_boxes:
                x0, y0, z0, x1, y1, z1 = rotate_xy_box(b, i)
                elements.append(wind_element(x0, y0, z0, x1, y1, z1, "rotor", "rotor", all_side=True))
    return {
        "parent": "minecraft:block/block",
        "textures": textures,
        "elements": elements,
    }


def blockstate_and_models():
    for block in BLOCKS:
        write_json(ASSETS / "blockstates" / f"{block}.json", {
            "variants": {
                "lit=false": {"model": f"mytime:block/{block}"},
                "lit=true": {"model": f"mytime:block/{block}_on"},
            }
        })
        is_wind = block.startswith("wind_turbine_tier")
        if is_wind:
            tier = int(block.replace("wind_turbine_tier", ""))
            for on in (False, True):
                suffix = "_on" if on else ""
                write_json(ASSETS / "models/block" / f"{block}{suffix}.json",
                           wind_turbine_model(tier, on, False))
            write_json(ASSETS / "models/item" / f"{block}.json", wind_turbine_model(tier, False, True))
        else:
            for on in (False, True):
                suffix = "_on" if on else ""
                tex = f"mytime:block/{block}{suffix}"
                top = f"mytime:block/{block}_top{suffix}"
                write_json(ASSETS / "models/block" / f"{block}{suffix}.json", cube_model(tex, top))
            write_json(ASSETS / "models/item" / f"{block}.json", {"parent": f"mytime:block/{block}"})

    for item in UPGRADE_ITEMS + ["wrench"]:
        write_json(ASSETS / "models/item" / f"{item}.json", {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"mytime:item/{item}"}
        })


def lang_files():
    zh = {
        "itemGroup.mytime.main": "我的时间",
        "block.mytime.generator_tier1": "一级发电机",
        "block.mytime.generator_tier2": "二级发电机",
        "block.mytime.generator_tier3": "三级发电机",
        "block.mytime.generator_tier4": "四级发电机",
        "block.mytime.generator_tier5": "五级发电机",
        "block.mytime.wind_turbine_tier1": "一级风力发电机",
        "block.mytime.wind_turbine_tier2": "二级风力发电机",
        "block.mytime.wind_turbine_tier3": "三级风力发电机",
        "block.mytime.wind_turbine_tier4": "四级风力发电机",
        "block.mytime.wind_turbine_tier5": "五级风力发电机",
        "block.mytime.solar_panel_tier1": "一级太阳能板",
        "block.mytime.solar_panel_tier2": "二级太阳能板",
        "block.mytime.solar_panel_tier3": "三级太阳能板",
        "block.mytime.solar_panel_tier4": "四级太阳能板",
        "block.mytime.solar_panel_tier5": "五级太阳能板",
        "block.mytime.energy_storage": "一级储电器",
        "block.mytime.energy_storage_tier2": "二级储电器",
        "block.mytime.energy_storage_tier3": "三级储电器",
        "block.mytime.energy_storage_tier4": "四级储电器",
        "block.mytime.energy_storage_tier5": "五级储电器",
        "item.mytime.tier_upgrade_2": "二级升阶核心",
        "item.mytime.tier_upgrade_3": "三级升阶核心",
        "item.mytime.tier_upgrade_4": "四级升阶核心",
        "item.mytime.tier_upgrade_5": "五级升阶核心",
        "item.mytime.capacity_upgrade": "容量升级插件",
        "item.mytime.efficiency_upgrade": "燃烧效率升级插件",
        "item.mytime.io_upgrade": "输入输出升级插件",
        "item.mytime.speed_upgrade": "速度升级插件",
        "item.mytime.wrench": "拆卸扳手",
        "tooltip.mytime.wrench": "右键机器：完整拆下并保留电量、燃料、液体、插件与面配置（优先级：扳手 > 升阶核心 > 容器加注 > 打开界面）",
        "tooltip.mytime.wrench.modded": "兼容常见模组扳手：通用扳手标签或白名单（Create / AE2 / Thermal / Powah；不包含 Mekanism Configurator）",
        "message.mytime.dismantled": "已用扳手拆下（保留内部数据）",
        "tooltip.mytime.generator.rate": "发电量：%s FE/t（每 20 tick %s FE）",
        "tooltip.mytime.generator.capacity": "基础储能：%s FE",
        "tooltip.mytime.generator.upgrades": "内置 32 个插件槽，每槽可堆叠 32 个插件",
        "tooltip.mytime.generator.fuel": "兼容原版与模组的固体/液体燃料；右上角可设置六个面的输入输出",
        "tooltip.mytime.wind.rate": "风力发电：基础 %s FE/t（× 风力系数 × 插件加成）",
        "tooltip.mytime.wind.factors": "风力系数 = 高度档位（0.5~2.5）× 天气（晴 1.0 / 雨 1.25 / 雷 1.5），顶部被遮挡时为 0",
        "tooltip.mytime.solar.rate": "太阳能发电：基础 %s FE/t（满阳光正午，× 日照系数 × 插件加成）",
        "tooltip.mytime.solar.factors": "日照系数 = 昼夜（正午 1.0、夜晚 0）× 天气（晴 1.0 / 雨 0.6 / 雷 0.3），顶部被遮挡时不发电",
        "tooltip.mytime.tier_upgrade": "将 %s 级机器升级为 %s 级（发电机 / 风力发电机 / 太阳能板 / 储电器通用）",
        "tooltip.mytime.tier_upgrade_usage": "手持对机器右键，或在合成台与机器合成；保留电量、燃料、液体与插件",
        "tooltip.mytime.capacity_upgrade": "每个：基础储能 +25%（每槽可堆叠 32 个）",
        "tooltip.mytime.efficiency_upgrade": "每个：燃料总发电量 +25%，风力发电机 / 太阳能板输出 +25%",
        "tooltip.mytime.io_upgrade": "每个：每次自动输入/输出 +1 个物品，液体燃料自动输入 +1000 mB",
        "tooltip.mytime.speed_upgrade": "专用速度插件：每个使机器速度 ×2",
        "tooltip.mytime.upgrade_slot_cost": "每槽最多堆叠 32 个（32 槽共 1024 个）；每装 1 个任意插件，机器速度 ×2",
        "tooltip.mytime.energy_storage.tier": "第 %s 级储电器",
        "tooltip.mytime.energy_storage.capacity": "基础储能：%s FE",
        "tooltip.mytime.energy_storage.transfer": "最大输入/输出：各 %s FE/t",
        "tooltip.mytime.energy_storage.slots": "内置 %s 个充电槽，可给其他模组的 FE 设备充电",
        "tooltip.mytime.energy_storage.charge_rate": "单槽充电速度：%s FE/t",
        "tooltip.mytime.energy_storage.sides": "右上角「面配置」可单独设置每个面的能量/物品输入输出",
        "tooltip.mytime.energy_storage.link": "相邻储电器自动并联（默认最多 256 台，可配置；超出者独立运行；跨未加载区块暂不并网）",
        "tooltip.mytime.energy_storage.int_limit": "外部 FE 接口为 32 位（单次上限 2.1B）；模组内部机器间使用 64 位能量接口",
        "tooltip.mytime.energy_storage.upgrades": "支持容量/速度插件（每槽堆叠 32 个），也可用升阶核心或合成升级",
        "gui.mytime.liquid_fuel": "液体燃料",
        "gui.mytime.solid_fuel": "固体燃料",
        "gui.mytime.residue": "副产物",
        "gui.mytime.current_generation": "当前发电",
        "gui.mytime.rate_value": "%s FE/t",
        "gui.mytime.internal_storage": "内部存储",
        "gui.mytime.stored_value": "%s FE",
        "gui.mytime.capacity_value": "容量 %s FE",
        "gui.mytime.transfer_value": "传输 %s FE/t",
        "gui.mytime.upgrades_header": "升级插件 %s",
        "gui.mytime.auto_io.on": "自动 I/O：开",
        "gui.mytime.auto_io.off": "自动 I/O：关",
        "gui.mytime.auto_io.tooltip": "每 8 tick 自动从相邻容器抽取可燃物、从相邻储罐抽取液体燃料，并把空桶等副产物推入相邻容器（受面配置限制）。",
        "gui.mytime.tank_tooltip_title": "液体燃料仓",
        "gui.mytime.tank_tooltip_fluid": "液体：%s",
        "gui.mytime.tank_tooltip_amount": "储量：%s / %s mB",
        "gui.mytime.tank_tooltip_usage": "每 1 mB 可燃烧 20 tick（受效率插件加成）",
        "gui.mytime.tank_tooltip_accepts": "兼容岩浆与 #mytime:liquid_fuel / #c:fuels；右键可用岩浆桶加注",
        "gui.mytime.no_liquid_fuel": "空",
        "gui.mytime.burn_tooltip": "燃烧剩余：%s 秒 / 总计 %s 秒",
        "gui.mytime.burn_tooltip_idle": "当前未燃烧",
        "gui.mytime.burn_tooltip_eff": "效率插件：%s 个（燃料总产出 ×%s）",
        "gui.mytime.speed_tooltip": "已装插件 %s 个：每个使速度 ×2，当前速度 ×%s（默认 2^60 封顶，可在配置调整）",
        "gui.mytime.speed_capped": "（已达上限）",
        "gui.mytime.energy_tooltip": "内部存储：%s / %s FE",
        "gui.mytime.energy_tooltip_rate": "当前发电：%s FE/t（每 20 tick %s FE）",
        "gui.mytime.energy_tooltip_ports": "右上角「面配置」可分别设置能量/物品/流体的六面输入输出",
        "gui.mytime.energy_tooltip_upgrades": "插件：容量 %s · 效率 %s · 输入输出 %s · 速度 %s",
        "gui.mytime.storage_tooltip_upgrades": "插件：容量 %s · 速度 %s",
        "gui.mytime.wind_tooltip_title": "风力发电机",
        "gui.mytime.wind_tooltip_height": "高度档位：5 档风力系数（×0.5 / ×1.0 / ×1.5 / ×2.0 / ×2.5），越高越大",
        "gui.mytime.wind_tooltip_weather": "天气：晴 ×1.0 / 雨 ×1.25 / 雷 ×1.5；顶部被方块遮挡则无法发电",
        "gui.mytime.wind_tooltip_upgrades": "插件：容量 %s · 效率 %s · 速度 %s",
        "gui.mytime.solar_generation": "太阳能发电",
        "gui.mytime.sun_factor": "日照系数 %s",
        "gui.mytime.sun_factor_value": "×%s",
        "gui.mytime.sun_night": "夜晚：停止发电",
        "gui.mytime.solar_tooltip_title": "太阳能板",
        "gui.mytime.solar_tooltip_time": "日照：白天随太阳升高由 0 增至 1.0（正午最强），夜晚为 0",
        "gui.mytime.solar_tooltip_weather": "天气：晴 ×1.0 / 雨 ×0.6 / 雷 ×0.3；顶部被方块遮挡则无法发电",
        "gui.mytime.solar_tooltip_upgrades": "插件：容量 %s · 效率 %s · 速度 %s",
        "gui.mytime.wind_generation": "风力发电",
        "gui.mytime.wind_factor": "风力系数 %s",
        "gui.mytime.wind_factor_value": "×%s",
        "gui.mytime.sky_open": "顶部开阔：正常发电",
        "gui.mytime.sky_blocked": "顶部被遮挡：停止发电",
        "gui.mytime.charge_slots": "充电槽",
        "gui.mytime.charge_rate": "单槽充电",
        "gui.mytime.charge_rate_value": "%s FE/t·槽",
        "gui.mytime.linked_cells": "储电器网络",
        "gui.mytime.linked_cells_value": "%s 台",
        "gui.mytime.own_unit_value": "本台 %s / %s",
        "gui.mytime.charge_tooltip_own": "本台电量：%s / %s FE（并网时全网共用电量池：充入按成员顺序填充、抽出按成员顺序扣减；代表节点所在区块卸载后，其余成员会自动选出新的代表节点接管）",
        "gui.mytime.charge_tooltip_title": "充电与储电器网络",
        "gui.mytime.charge_tooltip_rate": "单槽充电速度：%s FE/t（受速度插件 ×2 加成）",
        "gui.mytime.charge_tooltip_linked": "相邻储电器自动并联（默认最多 256 台，可配置；超出者独立；跨未加载区块暂不并网，加载后自动重连）",
        "gui.mytime.charge_tooltip_total": "当前网络 %s 台，总充电 %s FE/t",
        "gui.mytime.side_config": "面配置",
        "gui.mytime.side_config.open": "面配置 ▲",
        "gui.mytime.side_config.tooltip": "参考 Mekanism 的六面配置：分别设置每个面的输入/输出",
        "gui.mytime.side_config.hint": "点击格子循环切换",
        "gui.mytime.channel.energy": "能量",
        "gui.mytime.channel.item": "物品",
        "gui.mytime.channel.fluid": "流体",
        "gui.mytime.face.up": "上",
        "gui.mytime.face.down": "下",
        "gui.mytime.face.north": "北",
        "gui.mytime.face.south": "南",
        "gui.mytime.face.west": "西",
        "gui.mytime.face.east": "东",
        "gui.mytime.mode.none": "关",
        "gui.mytime.mode.in": "入",
        "gui.mytime.mode.out": "出",
        "gui.mytime.mode.both": "双",
        "message.mytime.upgraded": "机器已升级至 %s 级",
        "message.mytime.upgrade_wrong_target": "升级核心不匹配：当前需要 %s 级升阶核心",
        "message.mytime.max_tier": "已是最高等级（5 级）",
        "message.mytime.upgrade_not_accepted": "储电器只接受容量 / 速度插件",
    }
    en = {
        "itemGroup.mytime.main": "My Time",
        "block.mytime.generator_tier1": "Generator Tier 1",
        "block.mytime.generator_tier2": "Generator Tier 2",
        "block.mytime.generator_tier3": "Generator Tier 3",
        "block.mytime.generator_tier4": "Generator Tier 4",
        "block.mytime.generator_tier5": "Generator Tier 5",
        "block.mytime.wind_turbine_tier1": "Wind Turbine Tier 1",
        "block.mytime.wind_turbine_tier2": "Wind Turbine Tier 2",
        "block.mytime.wind_turbine_tier3": "Wind Turbine Tier 3",
        "block.mytime.wind_turbine_tier4": "Wind Turbine Tier 4",
        "block.mytime.wind_turbine_tier5": "Wind Turbine Tier 5",
        "block.mytime.solar_panel_tier1": "Solar Panel Tier 1",
        "block.mytime.solar_panel_tier2": "Solar Panel Tier 2",
        "block.mytime.solar_panel_tier3": "Solar Panel Tier 3",
        "block.mytime.solar_panel_tier4": "Solar Panel Tier 4",
        "block.mytime.solar_panel_tier5": "Solar Panel Tier 5",
        "block.mytime.energy_storage": "Energy Storage Tier 1",
        "block.mytime.energy_storage_tier2": "Energy Storage Tier 2",
        "block.mytime.energy_storage_tier3": "Energy Storage Tier 3",
        "block.mytime.energy_storage_tier4": "Energy Storage Tier 4",
        "block.mytime.energy_storage_tier5": "Energy Storage Tier 5",
        "item.mytime.tier_upgrade_2": "Tier 2 Upgrade Core",
        "item.mytime.tier_upgrade_3": "Tier 3 Upgrade Core",
        "item.mytime.tier_upgrade_4": "Tier 4 Upgrade Core",
        "item.mytime.tier_upgrade_5": "Tier 5 Upgrade Core",
        "item.mytime.capacity_upgrade": "Capacity Upgrade",
        "item.mytime.efficiency_upgrade": "Efficiency Upgrade",
        "item.mytime.io_upgrade": "Input/Output Upgrade",
        "item.mytime.speed_upgrade": "Speed Upgrade",
        "item.mytime.wrench": "My Time Wrench",
        "tooltip.mytime.wrench": "Right-click a machine to pick it up with energy, fuel, fluids, upgrades and side config intact (priority: wrench > tier core > fluid container > open GUI)",
        "tooltip.mytime.wrench.modded": "Works with common wrench tags and a whitelist (Create / AE2 / Thermal / Powah; Mekanism Configurator is excluded)",
        "message.mytime.dismantled": "Dismantled with wrench (contents preserved)",
        "tooltip.mytime.generator.rate": "Generation: %s FE/t (%s FE per 20 ticks)",
        "tooltip.mytime.generator.capacity": "Base storage: %s FE",
        "tooltip.mytime.generator.upgrades": "32 upgrade slots, each stacking up to 32 upgrades",
        "tooltip.mytime.generator.fuel": "Vanilla + modded solid/liquid fuels; per-face I/O in the top-right panel",
        "tooltip.mytime.wind.rate": "Wind power: base %s FE/t (x wind factor x upgrade bonus)",
        "tooltip.mytime.wind.factors": "Wind factor = height tier (0.5-2.5) x weather (clear 1.0 / rain 1.25 / thunder 1.5); 0 if the sky is blocked",
        "tooltip.mytime.solar.rate": "Solar power: base %s FE/t (full sun at noon, x sun factor x upgrade bonus)",
        "tooltip.mytime.solar.factors": "Sun factor = time of day (noon 1.0, night 0) x weather (clear 1.0 / rain 0.6 / thunder 0.3); 0 if the sky is blocked",
        "tooltip.mytime.tier_upgrade": "Upgrades a Tier %s machine to Tier %s (generators / wind turbines / solar panels / storages)",
        "tooltip.mytime.tier_upgrade_usage": "Right-click a machine, or craft it together with the machine; keeps energy, fuel, fluid and upgrades",
        "tooltip.mytime.capacity_upgrade": "Each: +25% base energy storage (stacks to 32 per slot)",
        "tooltip.mytime.efficiency_upgrade": "Each: +25% total FE from fuel, +25% wind turbine / solar panel output",
        "tooltip.mytime.io_upgrade": "Each: +1 item per auto I/O cycle and +1000 mB auto liquid input",
        "tooltip.mytime.speed_upgrade": "Speed upgrade: each installed upgrade doubles machine speed",
        "tooltip.mytime.upgrade_slot_cost": "Stacks up to 32 per slot (1024 total); every installed upgrade doubles machine speed",
        "tooltip.mytime.energy_storage.tier": "Energy Storage Tier %s",
        "tooltip.mytime.energy_storage.capacity": "Base storage: %s FE",
        "tooltip.mytime.energy_storage.transfer": "Max input/output: %s FE/t each",
        "tooltip.mytime.energy_storage.slots": "%s charging slots for FE-powered items from any mod",
        "tooltip.mytime.energy_storage.charge_rate": "Charge rate per slot: %s FE/t",
        "tooltip.mytime.energy_storage.sides": "Per-face energy/item I/O can be set in the top-right side panel",
        "tooltip.mytime.energy_storage.link": "Adjacent storages auto-link (default max 256, configurable; extras stay independent; unloaded chunks temporarily disconnect)",
        "tooltip.mytime.energy_storage.int_limit": "External FE is 32-bit (2.1B per call); My Time machines use an internal 64-bit energy capability",
        "tooltip.mytime.energy_storage.upgrades": "Accepts capacity/speed upgrades (32 per slot), tier cores or crafting upgrades",
        "gui.mytime.liquid_fuel": "Fluid",
        "gui.mytime.solid_fuel": "Fuel",
        "gui.mytime.residue": "Residue",
        "gui.mytime.current_generation": "Generation",
        "gui.mytime.rate_value": "%s FE/t",
        "gui.mytime.internal_storage": "Stored Energy",
        "gui.mytime.stored_value": "%s FE",
        "gui.mytime.capacity_value": "Capacity %s FE",
        "gui.mytime.transfer_value": "Transfer %s FE/t",
        "gui.mytime.upgrades_header": "Upgrades %s",
        "gui.mytime.auto_io.on": "Auto I/O: ON",
        "gui.mytime.auto_io.off": "Auto I/O: OFF",
        "gui.mytime.auto_io.tooltip": "Every 8 ticks: pulls burnable items and liquid fuel from adjacent containers/tanks, and pushes residue into adjacent containers (obeys side config).",
        "gui.mytime.tank_tooltip_title": "Liquid Fuel Tank",
        "gui.mytime.tank_tooltip_fluid": "Fluid: %s",
        "gui.mytime.tank_tooltip_amount": "Amount: %s / %s mB",
        "gui.mytime.tank_tooltip_usage": "Each 1 mB burns for 20 ticks (boosted by efficiency upgrades)",
        "gui.mytime.tank_tooltip_accepts": "Accepts lava and #mytime:liquid_fuel / #c:fuels; right-click with a lava bucket to fill",
        "gui.mytime.no_liquid_fuel": "Empty",
        "gui.mytime.burn_tooltip": "Burn remaining: %s s / %s s total",
        "gui.mytime.burn_tooltip_idle": "Not burning",
        "gui.mytime.burn_tooltip_eff": "Efficiency upgrades: %s (fuel output x%s)",
        "gui.mytime.speed_tooltip": "Installed upgrades: %s, each doubles speed; current speed x%s (default cap 2^60, configurable)",
        "gui.mytime.speed_capped": " (capped)",
        "gui.mytime.energy_tooltip": "Stored: %s / %s FE",
        "gui.mytime.energy_tooltip_rate": "Generation: %s FE/t (%s FE per 20 ticks)",
        "gui.mytime.energy_tooltip_ports": "Use the top-right side panel to set per-face energy/item/fluid I/O",
        "gui.mytime.energy_tooltip_upgrades": "Upgrades: capacity %s, efficiency %s, I/O %s, speed %s",
        "gui.mytime.storage_tooltip_upgrades": "Upgrades: capacity %s, speed %s",
        "gui.mytime.wind_tooltip_title": "Wind Turbine",
        "gui.mytime.wind_tooltip_height": "Height: 5 wind tiers (x0.5 / x1.0 / x1.5 / x2.0 / x2.5), higher is stronger",
        "gui.mytime.wind_tooltip_weather": "Weather: clear x1.0 / rain x1.25 / thunder x1.5; blocked sky stops generation",
        "gui.mytime.wind_tooltip_upgrades": "Upgrades: capacity %s, efficiency %s, speed %s",
        "gui.mytime.solar_generation": "Solar Power",
        "gui.mytime.sun_factor": "Sun factor %s",
        "gui.mytime.sun_factor_value": "x%s",
        "gui.mytime.sun_night": "Night: no output",
        "gui.mytime.solar_tooltip_title": "Solar Panel",
        "gui.mytime.solar_tooltip_time": "Sunlight: rises with the sun from 0 to 1.0 (peak at noon), 0 at night",
        "gui.mytime.solar_tooltip_weather": "Weather: clear x1.0 / rain x0.6 / thunder x0.3; blocked sky stops generation",
        "gui.mytime.solar_tooltip_upgrades": "Upgrades: capacity %s, efficiency %s, speed %s",
        "gui.mytime.wind_generation": "Wind Power",
        "gui.mytime.wind_factor": "Wind factor %s",
        "gui.mytime.wind_factor_value": "x%s",
        "gui.mytime.sky_open": "Open sky: generating",
        "gui.mytime.sky_blocked": "Sky blocked: stopped",
        "gui.mytime.charge_slots": "Charge Items",
        "gui.mytime.charge_rate": "Charge/slot",
        "gui.mytime.charge_rate_value": "%s FE/t per slot",
        "gui.mytime.linked_cells": "Storage Network",
        "gui.mytime.linked_cells_value": "%s units",
        "gui.mytime.own_unit_value": "This %s / %s",
        "gui.mytime.charge_tooltip_own": "This unit: %s / %s FE (pooled network fills/drains members in order; if the representative's chunk unloads, the remaining members automatically elect a new representative)",
        "gui.mytime.charge_tooltip_title": "Charging & Storage Network",
        "gui.mytime.charge_tooltip_rate": "Charge per slot: %s FE/t (doubled by speed upgrades)",
        "gui.mytime.charge_tooltip_linked": "Adjacent storages auto-link (default max 256, configurable; extras stay independent; unloaded chunks temporarily disconnect and rejoin on load)",
        "gui.mytime.charge_tooltip_total": "Network: %s units, total charge %s FE/t",
        "gui.mytime.side_config": "Sides",
        "gui.mytime.side_config.open": "Sides ▲",
        "gui.mytime.side_config.tooltip": "Mekanism-style side config: set input/output for every face",
        "gui.mytime.side_config.hint": "Click cell to cycle",
        "gui.mytime.channel.energy": "Energy",
        "gui.mytime.channel.item": "Items",
        "gui.mytime.channel.fluid": "Fluid",
        "gui.mytime.face.up": "U",
        "gui.mytime.face.down": "D",
        "gui.mytime.face.north": "N",
        "gui.mytime.face.south": "S",
        "gui.mytime.face.west": "W",
        "gui.mytime.face.east": "E",
        "gui.mytime.mode.none": "OFF",
        "gui.mytime.mode.in": "IN",
        "gui.mytime.mode.out": "OUT",
        "gui.mytime.mode.both": "BOTH",
        "message.mytime.upgraded": "Machine upgraded to Tier %s",
        "message.mytime.upgrade_wrong_target": "Wrong upgrade core: Tier %s core required",
        "message.mytime.max_tier": "Already at max tier (5)",
        "message.mytime.upgrade_not_accepted": "Energy storage only accepts capacity / speed upgrades",
    }
    write_json(ASSETS / "lang/zh_cn.json", zh)
    write_json(ASSETS / "lang/en_us.json", en)


def recipe(name, pattern, key, result, count=1, category="misc"):
    write_json(DATA / "mytime/recipe" / f"{name}.json", {
        "type": "minecraft:crafting_shaped",
        "category": category,
        "key": {k: {"item": v} for k, v in key.items()},
        "pattern": pattern,
        "result": {"count": count, "id": f"mytime:{result}"}
    })


def shapeless(name, ingredients, result, count=1, category="misc"):
    write_json(DATA / "mytime/recipe" / f"{name}.json", {
        "type": "minecraft:crafting_shapeless",
        "category": category,
        "ingredients": [{"item": i} for i in ingredients],
        "result": {"count": count, "id": f"mytime:{result}"}
    })


def storage_name(tier):
    return "energy_storage" if tier == 1 else f"energy_storage_tier{tier}"


def recipes():
    I = "minecraft:iron_ingot"
    G = "minecraft:gold_ingot"
    GB = "minecraft:gold_block"
    D = "minecraft:diamond"
    R = "minecraft:redstone"
    GL = "minecraft:glass"

    recipe("generator_tier1", [" I ", "IFI", "IRI"],
           {"I": I, "F": "minecraft:furnace", "R": R}, "generator_tier1")
    recipe("wind_turbine_tier1", [" I ", "IBI", "IRI"],
           {"I": I, "B": GL, "R": R}, "wind_turbine_tier1")
    recipe("solar_panel_tier1", ["GGG", "IRI", "III"],
           {"G": GL, "I": I, "R": R}, "solar_panel_tier1")
    recipe("energy_storage", ["IGI", "RDR", "IGI"],
           {"I": I, "G": G, "R": R, "D": D}, "energy_storage", category="redstone")
    recipe("tier_upgrade_2", [" I ", "GDG", " I "],
           {"I": I, "G": G, "D": D}, "tier_upgrade_2")
    recipe("tier_upgrade_3", [" D ", "GPG", " D "],
           {"D": D, "G": G, "P": "mytime:tier_upgrade_2"}, "tier_upgrade_3")
    recipe("tier_upgrade_4", [" D ", "GPG", " D "],
           {"D": D, "G": GB, "P": "mytime:tier_upgrade_3"}, "tier_upgrade_4")
    recipe("tier_upgrade_5", ["DGD", "GPG", "DGD"],
           {"D": D, "G": GB, "P": "mytime:tier_upgrade_4"}, "tier_upgrade_5")
    recipe("capacity_upgrade", ["IRI", "RGR", "IRI"],
           {"I": I, "R": R, "G": G}, "capacity_upgrade", count=4)
    recipe("efficiency_upgrade", [" I ", "GBG", " I "],
           {"I": I, "G": G, "B": "minecraft:blaze_powder"}, "efficiency_upgrade", count=4)
    recipe("io_upgrade", [" I ", "GHG", " I "],
           {"I": I, "G": G, "H": "minecraft:hopper"}, "io_upgrade", count=4)
    recipe("speed_upgrade", [" I ", "SGS", " I "],
           {"I": I, "G": G, "S": "minecraft:sugar"}, "speed_upgrade", count=4)
    recipe("wrench", [" I ", "IGI", " I "],
           {"I": I, "G": G}, "wrench")

    # Crafting upgrades: machine + matching tier core -> next tier machine (shapeless)
    for t in (2, 3, 4, 5):
        core = f"mytime:tier_upgrade_{t}"
        shapeless(f"upgrade_generator_tier{t}",
                  [f"mytime:generator_tier{t - 1}", core], f"generator_tier{t}")
        shapeless(f"upgrade_wind_turbine_tier{t}",
                  [f"mytime:wind_turbine_tier{t - 1}", core], f"wind_turbine_tier{t}")
        shapeless(f"upgrade_solar_panel_tier{t}",
                  [f"mytime:solar_panel_tier{t - 1}", core], f"solar_panel_tier{t}")
        shapeless(f"upgrade_energy_storage_tier{t}",
                  [f"mytime:{storage_name(t - 1)}", core], storage_name(t))


def loot_tables():
    for block in BLOCKS:
        write_json(DATA / "mytime/loot_table/blocks" / f"{block}.json", {
            "type": "minecraft:block",
            "pools": [{
                "bonus_rolls": 0.0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": f"mytime:{block}"}],
                "rolls": 1.0
            }],
            "random_sequence": f"mytime:blocks/{block}"
        })


def tags():
    write_json(DATA / "minecraft/tags/block/mineable/pickaxe.json", {
        "replace": False,
        "values": [f"mytime:{b}" for b in BLOCKS]
    })
    write_json(DATA / "minecraft/tags/block/needs_stone_tool.json", {
        "replace": False,
        "values": [f"mytime:{b}" for b in BLOCKS]
    })
    write_json(DATA / "mytime/tags/fluid/liquid_fuel.json", {
        "replace": False,
        "values": ["minecraft:lava", "minecraft:flowing_lava"]
    })


def main():
    blockstate_and_models()
    lang_files()
    recipes()
    loot_tables()
    tags()
    print("Resources generated.")


if __name__ == "__main__":
    main()