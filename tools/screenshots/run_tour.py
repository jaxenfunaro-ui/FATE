#!/usr/bin/env python3
"""Runs the scripted client screenshot tour and reports what it produced.

    python tools/screenshots/run_tour.py                 # the whole tour
    python tools/screenshots/run_tour.py church lair     # only these sections (plus setup)

Section names are the section("...") calls in ScreenshotTour.script(): the structures are
zeppelin, ubw, hill, church, lair, clock_tower, albion, branch and matou; mystic_codes shows the
Mystic Codes section. `terrain` plays alone in a normal world and shows each overworld structure
where it generated naturally; `variants` places every structure's variants side by side.
Launches the `screenshotTour` Gradle run (game directory run-screenshots/, separate from run/),
which creates a fresh flat world, plays client/dev/ScreenshotTour.java and quits by itself. A game
window appears for about a minute; it needs no input. Shots are written to
run-screenshots/screenshots/tour_*.png.
"""
from __future__ import annotations

import os
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from fate_paths import OUT  # noqa: E402
SHOTS = OUT / "run-screenshots" / "screenshots"
EXPECTED = [
    "01_hud_idle_hotbar", "02_circuits_open", "03_full_aria_chanting", "04_reinforced_body",
    "05_inventory_all_items", "06_creative_tab", "07_gandr_machine_gun", "08_traced_sword",
    "09_zelretch_beam", "10_volumen_guard", "11_jewel_burst", "12_blocks",
    "13_held_codes_first_person", "14_held_codes_third_person", "15_dropped_3d_items", "16_black_key_flight",
    "17_grimoires", "18_lineage_table_screen", "19_workshop_and_fields",
    "20_flame_lance", "21_origin_effects", "22_familiars", "23_trimmau", "24_owl_senses",
    "25_circuits_arm_idle", "26_circuits_arm_chanting", "27_circuits_arm_overheat", "27_circuits_body_third_person", "27_circuits_body_back",
    "28_eye_ritual_and_rodin", "29_mystic_eyes_open", "29_mystic_eyes_closed", "29_eye_flame", "29_eye_distortion", "29_eye_petrification", "29_eye_death_perception", "29_eye_binding", "29_eye_enchantment", "29_eye_seeing_emotions", "30_mystic_eye_killers", "30_mystic_eye_killers_ciel", "30_mystic_eye_killers_mikiya", "30_mystic_eye_killers_touko", "30_mystic_eye_killers_mash", "31_rail_zeppelin", "31_rail_zeppelin_auction", "31_rail_zeppelin_dining", "31_rail_zeppelin_lobby", "31_rail_zeppelin_sleeper", "31_rail_zeppelin_face", "31_rail_zeppelin_side",
    "32_rho_aias", "33_ubw_fire", "34_ubw_twilight", "35_ubw_launch", "36_ubw_embers", "37_ubw_sky_first_person",
    "38_origin_ritual", "39_hill_of_swords",
    "40_falchions_held", "40_falchions_first_person", "40_caladbolg_first_person", "40_caladbolg_held", "40_hrunting_and_bow_held", "40_overedge_held", "40_overedge_first_person",
    "41_church", "41_church_facade", "41_church_nave", "41_church_altar", "42_lair", "42_lair_hall", "42_lair_cellar", "44_church_and_vampire_mobs", "44_vampires_close", "44_clergy_close", "43_vampire_hud", "45_phase10_icons", "46_vestments_worn", "46_excarnation_crows", "47_agency_and_roa", "48_nrvnqsr_chaos",
    "48_clock_tower_campus", "48_clock_tower_mystile", "48_clock_tower_high_street", "48_clock_tower_stair", "48_association_magi", "49_albion_magisfair", "49_albion_magisfair_city", "49_albion_od_vena", "49_albion_ancient_heart", "49_albion_observatory",
    "48_branch_chapter", "48_branch_chapter_reception", "50_matou_house", "50_matou_worm_pit", "51_matou_worms", "52_shadow_tendril", "53_phase12_icons",
    "54_mystic_codes_blocks", "55_mystic_codes_held", "56_mystic_codes_held_2", "57_primeval_battery_bolt", "58_mystic_codes_icons",
    "59_alchemy_creatures", "59_alchemy_held", "59_alchemy_icons",
    "65_witchcraft_cauldron", "65_witchcraft_broom", "65_witchcraft_effects",
    "66_workshops_intruder", "66_workshops_historical", "66_workshops_earth", "66_workshops_heavens", "66_workshops_tohsaka_basement",
    "67_spatial_isolation", "67_spatial_shape_replacement", "67_spatial_displace", "67_spatial_transfer", "67_spatial_hounouden_shuku", "67_spatial_rokudou_kyoukai", "67_spatial_ogawa_apartment", "67_spatial_ogawa_top_floor",
    "62_true_magic_items", "62_kaleidostick_held", "62_observation_room", "62_mirror_world", "63_command_spells", "63_command_spells_spent", "63_summoning_circle", "63_summoning", "63_servant", "63_servant_attack", "63_excalibur", "63_partial_access", "63_archer", "63_unlimited_blade_works", "63_partial_access_ubw", "63_lancer", "63_gae_bolg", "63_partial_access_gae_bolg", "63_rider", "63_bellerophon", "63_blood_fort_andromeda", "63_partial_access_bellerophon", "63_caster", "63_rain_of_light", "63_kojirou_summoned", "63_partial_access_rule_breaker", "63_assassin", "63_tsubame_gaeshi", "63_partial_access_tsubame_gaeshi", "63_berserker", "63_god_hand", "63_partial_access_god_hand", "63_trance_mediumship", "63_trance_excalibur", "63_npc_masters", "63_npc_magus", "63_npc_master_fight", "63_grail_war_begins", "63_grail_manifests", "63_black_mud", "63_saber_alter", "63_excalibur_morgan", "63_angra_mainyu", "63_partial_access_excalibur_morgan", "63_third_granted", "63_dress_of_heaven", "63_dress_of_heaven_twisted", "63_soul_into_vessel", "63_einzbern_rite", "63_avalon_utopia", "63_greater_grail", "63_ryuudou_hall", "63_einzbern_lobby", "63_einzbern_courtyard", "63_einzbern_cellar", "63_einzbern_workshop",
]


def main() -> int:
    sections = sys.argv[1:]
    for old in SHOTS.glob("tour_*"):
        old.unlink()
    if OUT == ROOT:  # building inside OneDrive: clear outputs it may have turned into placeholders
        for d in ("build/classes", "build/resources"):
            shutil.rmtree(ROOT / d, ignore_errors=True)
    gradlew = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    log = OUT / "run-screenshots" / "tour.log"
    log.parent.mkdir(exist_ok=True)
    with open(log, "w", encoding="utf-8", errors="replace") as out:
        args = [str(gradlew), "runScreenshotTour", "--console=plain"]
        if sections:
            args.append("-Pfate_tour=" + ",".join(sections))
        if "terrain" in sections:  # natural generation on real ground needs a normal world
            args.append("-Pfate_tour_world=normal")
        code = subprocess.run(args, cwd=ROOT,
                              stdout=out, stderr=subprocess.STDOUT, timeout=1200).returncode

    done = (SHOTS / "tour_done.txt").exists()
    if sections:  # a partial run: report what it made instead of checking the full list
        made = sorted(SHOTS.glob("tour_*.png"))
        for p in made:
            print(f"ok      {p}")
        print(f"\ngradle exit {code}; tour {'finished' if done else 'did NOT finish'} ({len(made)} shots); log: {log}")
        return 0 if done and made else 1
    missing = [n for n in EXPECTED if not (SHOTS / f"tour_{n}.png").exists()]
    for n in EXPECTED:
        p = SHOTS / f"tour_{n}.png"
        print(f"{'ok     ' if p.exists() else 'MISSING'} {p}")
    print(f"\ngradle exit {code}; tour {'finished' if done else 'did NOT finish'}; log: {log}")
    return 0 if done and not missing else 1


if __name__ == "__main__":
    sys.exit(main())
