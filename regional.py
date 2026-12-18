"""Only additive tags. Missing providers do not invalidate a vanilla installation."""
REGIONS = {
    "japanese": ("cherry_grove bamboo_jungle","sugi_forest blooming_sugi_forest windswept_sugi_forest wisteria_forest bamboo_wetlands","bamboo_forest wisteria_grove"),
    "tundra": ("snowy_plains snowy_slopes","tundra sleeted_slopes","tundra frozen_tundra"),
    "tropical": ("jungle sparse_jungle","tropical_woods sparse_tropical_woods tropical_basin","rainforest sparse_rainforest tropics"),
    "karelian": ("taiga old_growth_pine_taiga old_growth_spruce_taiga snowy_taiga",
                 "boreal_taiga fir_forest coniferous_covert snowy_fir_forest",
                 "pine_taiga frozen_pine_taiga pine_slopes boreal_taiga cold_boreal_taiga old_growth_boreal_taiga"),
    "birch": ("birch_forest old_growth_birch_forest", "", "silver_birch_forest"),
    "alpine": ("meadow windswept_hills windswept_gravelly_hills",
               "alpine_clearings alpine_highlands blooming_highlands floral_ridges",
               "rocky_meadow highland_fields"),
    "pasture": ("plains sunflower_plains", "marigold_meadows carnation_fields", "clover_plains grassland"),
    "steppe": ("", "prairie xeric_plains drylands", "prairie steppe barley_fields"),
    "mediterranean": ("", "chaparral cypress_fields lavender_fields flowering_shrubland shrubland",
                      "shrubland dry_bushland chalk_cliffs"),
}

def regional_tags(put):
    root="data/bushify/tags/worldgen/biome/"
    for key,sets in REGIONS.items():
        values=[]
        for namespace,names in zip(("minecraft","natures_spirit","regions_unexplored"),sets):
            for name in names.split():
                value=namespace+":"+name
                values.append(value if namespace=="minecraft" else {"id":value,"required":False})
        put(root+"region/"+key,{"values":values})
    put(root+"regional",{"values":["#bushify:region/"+k for k in REGIONS]})
