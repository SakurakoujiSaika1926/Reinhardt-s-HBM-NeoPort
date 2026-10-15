param(
    [string]$LegacySnapshot = "gradle/verification/latest-upstream-crafting-recipes.json",
    [string]$RuntimeReport = "run-recipe-audit/recipe-audit.tsv",
    [string]$OutputReport = "build/reports/latest-upstream-crafting-recipes.txt",
    [switch]$FailOnMismatch
)

$ErrorActionPreference = "Stop"
$referenceCommit = "608fec4a83a1846864f0d7871f26408aabd3b5fc"
$snapshotHash = "7B18818FAC18EF83E5CDE0A8408FD9BE5E759878CF7B59BFAB92BD95B7A23E86"

if (-not (Test-Path -LiteralPath $LegacySnapshot -PathType Leaf)) {
    throw "Missing exact legacy crafting snapshot: $LegacySnapshot"
}
$actualSnapshotHash = (Get-FileHash -LiteralPath $LegacySnapshot -Algorithm SHA256).Hash
if ($actualSnapshotHash -cne $snapshotHash) {
    throw "Legacy crafting snapshot has SHA256 $actualSnapshotHash, expected $snapshotHash"
}
if (-not (Test-Path -LiteralPath $RuntimeReport -PathType Leaf)) {
    throw "Missing runtime recipe report: $RuntimeReport. Run runRecipeAudit first."
}

$snapshot = Get-Content -LiteralPath $LegacySnapshot -Raw | ConvertFrom-Json
if ($snapshot.referenceCommit -cne $referenceCommit) {
    throw "Legacy crafting snapshot commit is '$($snapshot.referenceCommit)', expected '$referenceCommit'"
}
$legacyRecipes = @($snapshot.recipes)
if ($legacyRecipes.Count -ne [int]$snapshot.count -or $legacyRecipes.Count -ne 3031) {
    throw "Legacy crafting snapshot contains $($legacyRecipes.Count) recipes, expected exactly 3031"
}

$currentItems = @{}
$recipeTypes = @{}
$craftingOutputs = @{}
$craftingShapes = @{}
$currentRecipes = @{}
$runtimeErrors = [System.Collections.Generic.List[string]]::new()

function Get-CurrentRecipe([string]$Id) {
    if (-not $currentRecipes.ContainsKey($Id)) {
        $currentRecipes[$Id] = [pscustomobject]@{
            Id = $Id
            Type = '-'
            Class = '-'
            Shape = '-'
            Width = 0
            Height = 0
            IngredientCount = 0
            OutputId = '-'
            OutputCount = 0
            OutputVariant = '-'
            Inputs = @{}
        }
    }
    return $currentRecipes[$Id]
}

foreach ($line in Get-Content -LiteralPath $RuntimeReport) {
    $parts = $line.Split("`t")
    if ($parts.Count -eq 0) { continue }
    switch ($parts[0]) {
        'ITEM' {
            if ($parts.Count -ge 2) { $currentItems[$parts[1]] = $true }
        }
        'RECIPE' {
            if ($parts.Count -ge 3) {
                $recipeTypes[$parts[1]] = $parts[2]
                $current = Get-CurrentRecipe $parts[1]
                $current.Type = $parts[2]
            }
        }
        'RECIPE_CLASS' {
            if ($parts.Count -ge 3) { (Get-CurrentRecipe $parts[1]).Class = $parts[2] }
        }
        'RECIPE_SHAPE' {
            if ($parts.Count -ge 3) {
                $craftingShapes[$parts[1]] = @($parts[2..($parts.Count - 1)])
                $current = Get-CurrentRecipe $parts[1]
                $current.Shape = $parts[2]
                if ($parts[2] -ceq 'SHAPED' -and $parts.Count -ge 5) {
                    $current.Width = [int]$parts[3]
                    $current.Height = [int]$parts[4]
                    $current.IngredientCount = $current.Width * $current.Height
                } elseif ($parts[2] -ceq 'SHAPELESS' -and $parts.Count -ge 4) {
                    $current.IngredientCount = [int]$parts[3]
                }
            }
        }
        'RECIPE_OUTPUT' {
            if ($parts.Count -lt 5) { continue }
            $recipeId = $parts[1]
            $current = Get-CurrentRecipe $recipeId
            $current.OutputId = $parts[2]
            $current.OutputCount = [int]$parts[3]
            $current.OutputVariant = $parts[4]
            if ($recipeTypes[$recipeId] -cne 'minecraft:crafting') { continue }
            $itemId = $parts[2]
            if (-not $craftingOutputs.ContainsKey($itemId)) {
                $craftingOutputs[$itemId] = [System.Collections.Generic.List[object]]::new()
            }
            $craftingOutputs[$itemId].Add([pscustomobject]@{
                Recipe = $recipeId
                Count = [int]$parts[3]
                Variant = $parts[4]
            })
        }
        'RECIPE_INPUT' {
            if ($parts.Count -lt 5) { continue }
            $current = Get-CurrentRecipe $parts[1]
            $inputIndex = [int]$parts[2]
            if (-not $current.Inputs.ContainsKey($inputIndex)) {
                $current.Inputs[$inputIndex] = [System.Collections.Generic.List[object]]::new()
            }
            $current.Inputs[$inputIndex].Add([pscustomobject]@{ Id=$parts[3]; Variant=$parts[4] })
        }
        'RECIPE_INPUT_ERROR' { $runtimeErrors.Add($line) }
        'RECIPE_ERROR' { $runtimeErrors.Add($line) }
    }
}

if ($runtimeErrors.Count -gt 0) {
    throw "Runtime recipe report contains $($runtimeErrors.Count) RECIPE_ERROR line(s)"
}

$materialDamage = @{
    30 = 'steel'; 31 = 'red_copper'; 33 = 'dura_steel'; 34 = 'saturnite';
    35 = 'starmetal'; 36 = 'tcalloy'; 37 = 'ferrouranium'; 38 = 'magnetized_tungsten';
    39 = 'combine_steel'; 42 = 'desh'; 43 = 'cdalloy'; 45 = 'dineutronium';
    46 = 'bismuth_bronze'; 47 = 'arsenic_bronze'; 48 = 'bscco'; 49 = 'gunmetal';
    50 = 'weaponsteel'; 400 = 'beryllium'; 699 = 'carbon'; 1300 = 'aluminium';
    2200 = 'titanium'; 2600 = 'iron'; 2900 = 'copper'; 4000 = 'zirconium';
    4100 = 'niobium'; 6000 = 'neodymium'; 7400 = 'tungsten'; 7699 = 'osmiridium';
    7900 = 'gold'; 8200 = 'lead'; 12600 = 'schrabidate'; 12626 = 'schrabidium';
    20001 = 'polymer'; 20002 = 'bakelite'; 20003 = 'rubber'; 20004 = 'pc'; 20005 = 'pvc'
}

# Material IDs used by legacy ItemBedrockOreNew/bedrock_ore_fragment.  The
# modern port deliberately flattened every metadata value into its own item.
$bedrockFragmentDamage = @{
    1='redstone'; 300='lithium'; 400='beryllium'; 401='emerald'; 500='boron';
    501='borax'; 600='coal'; 601='lignite'; 700='kno'; 900='fluorite';
    1100='sodium'; 1101='sodalite'; 1300='aluminium'; 1400='silicon'; 1401='asbestos';
    1430='diamond'; 1500='phosphorus'; 1600='sulfur'; 1701='chlorocalcite';
    1702='molysite'; 2200='titanium'; 2600='iron'; 2700='cobalt';
    2900='copper'; 2902='bauxite'; 2903='cryolite'; 3800='strontium';
    4000='zirconium'; 4100='niobium'; 4399='technetium'; 5700='lanthanium';
    6000='neodymium'; 7300='tantalium'; 7400='tungsten'; 7900='gold';
    8001='cinnabar'; 8200='lead'; 8300='bismuth'; 8410='polonium';
    8826='radium'; 9032='thorium'; 9200='uranium'; 9238='u238';
    20000='rareearth'
}

function Get-LegacyBasePath([object]$Stack) {
    if ($null -eq $Stack -or -not ($Stack.id -is [string])) { return '' }
    if (-not $Stack.id.StartsWith('hbm:')) { return $Stack.id }
    return $Stack.id.Substring(4) -replace '^(item\.|tile\.)', ''
}

function Get-UnlocalizedPath([object]$Stack) {
    if ($null -eq $Stack -or -not ($Stack.unlocalizedName -is [string])) { return '' }
    return $Stack.unlocalizedName -replace '^(item\.|tile\.)', ''
}

function Resolve-ModernOutput([object]$Stack) {
    $oldId = [string]$Stack.id
    if ($oldId.StartsWith('minecraft:')) { return $oldId }
    if (-not $oldId.StartsWith('hbm:')) { return $oldId }

    $base = Get-LegacyBasePath $Stack
    $unlocalized = Get-UnlocalizedPath $Stack
    $damage = [int]$Stack.damage

    if ($base -eq 'platemetal') {
        $colour = ($unlocalized -replace '^platemetal\.', '')
        if ($colour -eq 'base') { return 'reinhardtshbm:platemetal' }
        return 'reinhardtshbm:platemetal_' + $colour
    }
    if ($base -eq 'lightstone') {
        $form = ($unlocalized -replace '^lightstone\.', '')
        switch ($form) {
            'unrefined' { return 'reinhardtshbm:lightstone' }
            'tile' { return 'reinhardtshbm:lightstone_tile' }
            'bricks' { return 'reinhardtshbm:lightstone_bricks' }
            'bricks_chiseled' { return 'reinhardtshbm:lightstone_bricks_chiseled' }
            'chiseled' { return 'reinhardtshbm:lightstone_chiseled' }
            default { return 'reinhardtshbm:lightstone' }
        }
    }
    if ($base -eq 'parts_legendary') {
        return 'reinhardtshbm:parts_legendary_tier' + ($damage + 1)
    }
    # The latest legacy branch has both a placed guide terminal block and a
    # metadata-backed guide-book item under the same path.  The port keeps
    # those as two distinct registry entries.
    if ($base -eq 'book_guide' -and $oldId.StartsWith('hbm:item.')) {
        return 'reinhardtshbm:book_guide_book'
    }
    if ($base -eq 'gear_large' -and $damage -eq 1) {
        return 'reinhardtshbm:gear_large_steel'
    }
    if ($base -eq 'weapon_pipe_lead') {
        return 'reinhardtshbm:weapon_pipe_lead'
    }
    if ($base -eq 'sand_mix') {
        $sandVariant = switch ($damage) {
            0 { 'boron' }
            1 { 'lead' }
            2 { 'uranium' }
            3 { 'polonium' }
            4 { 'quartz' }
            default { '' }
        }
        if ($sandVariant) { return 'reinhardtshbm:sand_' + $sandVariant }
    }
    if ($base -eq 'battery_pack' -and $damage -ge 6) {
        $capacitor = switch ($damage) {
            6 { 'copper' }
            7 { 'gold' }
            8 { 'niobium' }
            9 { 'tantalum' }
            10 { 'bismuth' }
            11 { 'spark' }
            default { '' }
        }
        if ($capacitor) { return 'reinhardtshbm:battery_pack_capacitor_' + $capacitor }
    }
    if ($base -eq 'mass_storage') {
        switch ($damage) {
            0 { return 'reinhardtshbm:mass_storage_iron' }
            1 { return 'reinhardtshbm:mass_storage_desh' }
            2 { return 'reinhardtshbm:mass_storage' }
            3 { return 'reinhardtshbm:mass_storage_wood' }
        }
    }
    if ($base -match '^rod_zirnox_(.+)_depleted$') {
        return 'reinhardtshbm:rod_zirnox_depleted'
    }
    # The legacy Java field was named ingot_mercury, while its actual registry
    # ID and unlocalized name were nugget_mercury.  The modern full drop keeps
    # that registry ID; nugget_mercury_tiny is the 1/9 form.
    # Legacy ModItems.fallout is the loose item, not the identically named
    # thin fallout block used by the second crafting recipe.
    if ($base -eq 'fallout' -and $oldId.StartsWith('hbm:item.')) {
        return 'reinhardtshbm:falloutitem'
    }
    # These legacy metadata containers were flattened into distinct modern
    # registry entries.  Keep the report pointed at the actual modern item so
    # a genuinely missing recipe is not obscured by a nonexistent base ID.
    if ($base -eq 'stone_resource' -and $damage -eq 5) {
        return 'reinhardtshbm:stone_resource_bauxite'
    }
    if ($base -eq 'chunk_ore') {
        switch ($damage) {
            0 { return 'reinhardtshbm:chunk_ore_rare' }
            2 { return 'reinhardtshbm:chunk_ore_cryolite' }
        }
    }
    if ($base -eq 'cinnebar') {
        return 'reinhardtshbm:cinnabar'
    }
    if ($base -eq 'bedrock_ore_fragment' -and $bedrockFragmentDamage.ContainsKey($damage)) {
        return 'reinhardtshbm:bedrock_ore_fragment_' + $bedrockFragmentDamage[$damage]
    }
    if ($base -eq 'page_of_' -and $damage -ge 0 -and $damage -lt 8) {
        return 'reinhardtshbm:page_of_page' + ($damage + 1)
    }
    if ($base -eq 'oil_tar') {
        switch ($damage) {
            0 { return 'reinhardtshbm:oil_tar' }
            1 { return 'reinhardtshbm:oil_tar_crack' }
            2 { return 'reinhardtshbm:oil_tar_coal' }
            3 { return 'reinhardtshbm:oil_tar_wood' }
            4 { return 'reinhardtshbm:oil_tar_wax' }
            5 { return 'reinhardtshbm:oil_tar_paraffin' }
            default { return 'reinhardtshbm:oil_tar' }
        }
    }

    switch -Regex ($base) {
        '^(arc_electrode|chemical_dye|circuit|circuit_star_component|coke|grenade_extra|grenade_filling|grenade_fuze|grenade_shell|part_generic)$' {
            return 'reinhardtshbm:' + ($unlocalized -replace '\.', '_')
        }
        '^plant_flower$' {
            switch ($damage) {
                0 { return 'reinhardtshbm:plant_foxglove' }
                2 { return 'reinhardtshbm:plant_nightshade' }
                3 { return 'reinhardtshbm:plant_hemp' }
                default { return 'reinhardtshbm:plant_flower' }
            }
        }
        '^plant_item$' {
            switch ($damage) {
                0 { return 'reinhardtshbm:plant_item_tobacco' }
                1 { return 'reinhardtshbm:plant_item_rope' }
                default { return 'reinhardtshbm:plant_item' }
            }
        }
        '^pile_device$' { return 'reinhardtshbm:pile_' + (($unlocalized -split '\.')[-1]) }
        '^ingot_copper$' { return 'minecraft:copper_ingot' }
        '^block_copper$' { return 'minecraft:copper_block' }
        '^ingot_raw$' { return 'reinhardtshbm:ingot_raw_slag' }
        '^(bolt|plate_cast|plate_welded|shell|pipe|part_mechanism|part_barrel_heavy|part_barrel_light|part_receiver_heavy|part_receiver_light|part_stock|part_grip|scraps)$' {
            if ($materialDamage.ContainsKey($damage)) { return 'reinhardtshbm:' + $base + '_' + $materialDamage[$damage] }
        }
        '^wire_fine$' {
            if ($materialDamage.ContainsKey($damage)) { return 'reinhardtshbm:wire_' + $materialDamage[$damage] }
        }
        '^wire_dense$' {
            if ($materialDamage.ContainsKey($damage)) { return 'reinhardtshbm:wire_dense_' + $materialDamage[$damage] }
        }
    }

    return 'reinhardtshbm:' + $base
}

function Get-ExpectedVariant([object]$Stack) {
    if ($null -eq $Stack) { return '-' }
    $base = Get-LegacyBasePath $Stack
    $damage = [int]$Stack.damage
    $unlocalized = Get-UnlocalizedPath $Stack
    $suffix = if ($unlocalized.StartsWith($base + '.')) { $unlocalized.Substring($base.Length + 1) } else { '' }

    if ($base -in @(
        'battery_sc','brick_slab','cm_block','cm_circuit','cm_engine','cm_port','cm_sheet','cm_tank',
        'concrete_brick_slab','concrete_slab','conveyor_wand','pwr_fuel','rad_absorber','rod','rod_dual',
        'rod_quad','vinyl_tile'
    ) -and $suffix) { return $suffix }
    if ($base -eq 'watz_pellet' -and $suffix) { return 'custom_data:{watz_type:"' + $suffix + '"}' }
    if ($base -eq 'book_guide' -and ([string]$Stack.id).StartsWith('hbm:item.')) {
        $guideType = switch ($damage) {
            0 { 'test' }
            1 { 'rbmk' }
            2 { 'hadron' }
            3 { 'starter' }
            default { '' }
        }
        if ($guideType) { return 'custom_data:{guide_book_type:"' + $guideType + '"}' }
    }
    if ($base -eq 'ammo_arty') {
        return @(
            'ammo_arty','ammo_arty_classic','ammo_arty_he','ammo_arty_mini_nuke','ammo_arty_nuke',
            'ammo_arty_phosphorus','ammo_arty_mini_nuke_multi','ammo_arty_phosphorus_multi','ammo_arty_cargo'
        )[$damage]
    }
    if ($base -eq 'ammo_shell') {
        return @('stock','explosive','apfsds_t','apfsds_du','w9','stock','stock','stock','apfsds_du')[$damage]
    }
    if ($base -eq 'battery_pack' -and $damage -ge 0 -and $damage -le 5) {
        return @('battery_redstone','battery_lead','battery_lithium','battery_sodium','battery_schrabidium','battery_quantum')[$damage]
    }
    if ($base -eq 'ammo_standard' -and $suffix) { return $suffix }
    # BlockWoodStructure is a metadata block in the latest 1.7.10 source.
    # Its mutable ItemStack unlocalized name is not a reliable subtype key in
    # the exported table, so preserve the enum's declared metadata order:
    # ROOF(0), SCAFFOLD(1), CEILING(2).
    if ($base -eq 'wood_structure') {
        return @('roof','scaffold','ceiling')[$damage]
    }
    if ($base -eq 'block_coke' -and $suffix) { return 'custom_data:{type:"' + $suffix + '"}' }
    if ($base -in @('fluid_tank_full','fluid_barrel_full')) {
        $fluid = if ($suffix) { $suffix } else {
            switch ($damage) {
                1 { 'water' }
                7 { 'lava' }
                35 { 'peroxide' }
                40 { 'xenon' }
                55 { 'carbondioxide' }
                default { '' }
            }
        }
        if ($fluid) { return 'custom_data:{fluid:"' + $fluid + '"}' }
    }
    if ($base -eq 'concrete_colored' -or $base -eq 'concrete_colored_ext') { return 'meta:' + $damage }
    # Recipe component JSON is decoded to the compact numeric NBT form used by
    # the runtime stacks (for example {crayon:11b}).
    if ($base -eq 'crayon') { return 'custom_data:{crayon:' + $damage + 'b}' }
    if ($base -eq 'crucible') { return 'damage:' + $damage }
    if ($base -eq 'fence_metal' -and $damage -eq 1) { return 'custom_data:{post:1b}' }
    if ($base -eq 'filing_cabinet') { return 'variant:' + $damage + 'b' }
    if ($base -eq 'holotape_image' -and $damage -eq 1) { return 'holo_digamma' }
    if ($base -eq 'canned_conserve' -and $damage -eq 25) { return 'custom_data:{conserve:"recursion"}' }
    if ($base -eq 'ingot_steel_dusted') { return 'grade:' + $damage }
    if ($base -eq 'marshmallow') { return $(if ($damage -eq 1) { 'roasted' } else { 'raw' }) }
    if ($base -eq 'pellet_rtg_depleted') {
        $material = @('bismuth','mercury','neptunium','lead','zirconium','nickel')[$damage]
        if ($material) { return 'custom_data:{rtg_depleted_material:"' + $material + '"}' }
    }
    if ($base -in @('upgrade_stack','upgrade_ejector')) {
        # The legacy recipes call NBTTagCompound#setByte. Preserve the NBT
        # numeric type so the audit compares the actual component payload,
        # rather than treating byte 1b and integer 1 as different recipes.
        return 'custom_data:{tier:' + ($damage + 1) + 'b}'
    }
    if ($base -eq 'drone' -and $damage -ge 0 -and $damage -le 4) {
        return 'drone_type:' + $damage
    }
    if ($base -match '^nuclear_waste_(long|short)(_depleted)?(_tiny)?$') {
        return 'custom_data:{waste_class:' + $damage + 'b}'
    }
    if ($base -eq 'plushie') {
        # Latest BlockPlushie.PlushieType order is NONE, YOMI, NUMBERNINE.
        $plushieVariant = switch ($damage) { 1 {'custom_data:{type:"yomi"}'} 2 {'custom_data:{type:"numbernine"}'} default {'-'} }
        return $plushieVariant
    }
    if ($base -eq 'rod_zirnox') {
        $zirnoxVariant = switch ($damage) {
            0 {'natural_uranium_fuel'} 1 {'uranium_fuel'} 2 {'th232_fuel'} 3 {'thorium_fuel'}
            4 {'mox_fuel'} 5 {'plutonium_fuel'} 6 {'u233_fuel'} 7 {'u235_fuel'}
            8 {'les_fuel'} 9 {'lithium_fuel'} 10 {'zfb_mox_fuel'} default {'-'}
        }
        return $zirnoxVariant
    }
    if ($base -match '^rod_zirnox_(.+)_depleted$') {
        $zirnoxDepletedVariant = $Matches[1]
        if ($zirnoxDepletedVariant -eq 'zfb_mox') { return 'zfb_mox_fuel' }
        return $zirnoxDepletedVariant
    }
    # sand_mix metadata is represented by distinct flattened blocks, so the
    # modern stack carries no residual subtype component.
    if ($base -eq 'sand_mix') { return '-' }
    if ($base -eq 'stones_slab') { return @('tile','bricks')[$damage] }
    if ($base -match '^waste_' -and $damage -eq 1) { return 'custom_data:{spentFuelPoolCooling:1b}' }
    return '-'
}

function Test-RecipeInputId([object]$Recipe, [string]$Id) {
    if ($null -eq $Recipe.inputs) { return $false }
    return (($Recipe.inputs | ConvertTo-Json -Depth 40 -Compress).Contains('"id":"' + $Id + '"'))
}

function Resolve-VanillaInput([object]$Stack) {
    $id = [string]$Stack.id
    $damage = [int]$Stack.damage
    $name = (Get-UnlocalizedPath $Stack).ToLowerInvariant()
    $variant = if ($damage -eq 32767) { '*' } else { '-' }

    if ($damage -eq 32767) {
        $wildcardPaths = switch ($id) {
            'minecraft:dye' { @('black','red','green','brown','blue','purple','cyan','light_gray','gray','pink','lime','yellow','light_blue','magenta','orange','white') | ForEach-Object { "minecraft:$($_)_dye" } }
            'minecraft:wool' { @('white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black') | ForEach-Object { "minecraft:$($_)_wool" } }
            'minecraft:planks' { @('oak','spruce','birch','jungle','acacia','dark_oak') | ForEach-Object { "minecraft:$($_)_planks" } }
            'minecraft:log' { @('oak','spruce','birch','jungle') | ForEach-Object { "minecraft:$($_)_log" } }
            'minecraft:log2' { @('acacia','dark_oak') | ForEach-Object { "minecraft:$($_)_log" } }
            'minecraft:sapling' { @('oak','spruce','birch','jungle','acacia','dark_oak') | ForEach-Object { "minecraft:$($_)_sapling" } }
            'minecraft:leaves' { @('oak','spruce','birch','jungle') | ForEach-Object { "minecraft:$($_)_leaves" } }
            'minecraft:leaves2' { @('acacia','dark_oak') | ForEach-Object { "minecraft:$($_)_leaves" } }
            'minecraft:wooden_slab' { @('oak','spruce','birch','jungle','acacia','dark_oak') | ForEach-Object { "minecraft:$($_)_slab" } }
            'minecraft:sand' { @('minecraft:sand','minecraft:red_sand') }
            'minecraft:yellow_flower' { @('minecraft:dandelion') }
            'minecraft:red_flower' { @('minecraft:poppy','minecraft:blue_orchid','minecraft:allium','minecraft:azure_bluet','minecraft:red_tulip','minecraft:orange_tulip','minecraft:white_tulip','minecraft:pink_tulip','minecraft:oxeye_daisy') }
            'minecraft:stained_hardened_clay' { @('white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black') | ForEach-Object { "minecraft:$($_)_terracotta" } }
            'minecraft:stained_glass' { @('white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black') | ForEach-Object { "minecraft:$($_)_stained_glass" } }
            'minecraft:stained_glass_pane' { @('white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black') | ForEach-Object { "minecraft:$($_)_stained_glass_pane" } }
            'minecraft:carpet' { @('white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black') | ForEach-Object { "minecraft:$($_)_carpet" } }
            'minecraft:stonebrick' { @('minecraft:stone_bricks','minecraft:mossy_stone_bricks','minecraft:cracked_stone_bricks','minecraft:chiseled_stone_bricks') }
            default { @() }
        }
        if (@($wildcardPaths).Count -gt 0) {
            return @($wildcardPaths | ForEach-Object { [pscustomobject]@{Id=$_;Variant='-';Source="$id@*"} })
        }
    }

    $renamed = switch ($id) {
        'minecraft:reeds' { 'minecraft:sugar_cane' }
        'minecraft:brick_block' { 'minecraft:bricks' }
        'minecraft:lit_pumpkin' { 'minecraft:jack_o_lantern' }
        'minecraft:fireworks' { 'minecraft:firework_rocket' }
        'minecraft:firework_charge' { 'minecraft:firework_star' }
        'minecraft:netherbrick' { 'minecraft:nether_brick' }
        'minecraft:slime_ball' { 'minecraft:slime_ball' }
        'minecraft:wooden_door' { 'minecraft:oak_door' }
        'minecraft:fence' { 'minecraft:oak_fence' }
        'minecraft:trapdoor' { 'minecraft:oak_trapdoor' }
        'minecraft:boat' { 'minecraft:oak_boat' }
        'minecraft:melon_block' { 'minecraft:melon' }
        'minecraft:yellow_flower' { 'minecraft:dandelion' }
        'minecraft:record_11' { 'minecraft:music_disc_11' }
        'minecraft:record_13' { 'minecraft:music_disc_13' }
        'minecraft:record_blocks' { 'minecraft:music_disc_blocks' }
        'minecraft:record_cat' { 'minecraft:music_disc_cat' }
        'minecraft:record_chirp' { 'minecraft:music_disc_chirp' }
        'minecraft:record_far' { 'minecraft:music_disc_far' }
        'minecraft:record_mall' { 'minecraft:music_disc_mall' }
        'minecraft:record_mellohi' { 'minecraft:music_disc_mellohi' }
        'minecraft:record_stal' { 'minecraft:music_disc_stal' }
        'minecraft:record_strad' { 'minecraft:music_disc_strad' }
        'minecraft:record_wait' { 'minecraft:music_disc_wait' }
        'minecraft:record_ward' { 'minecraft:music_disc_ward' }
        default { $id }
    }

    if ($id -eq 'minecraft:dye') {
        $colours = @('black','red','green','brown','blue','purple','cyan','light_gray','gray','pink','lime','yellow','light_blue','magenta','orange','white')
        if ($damage -ge 0 -and $damage -lt $colours.Count) { $renamed = 'minecraft:' + $colours[$damage] + '_dye' }
    } elseif ($id -eq 'minecraft:planks') {
        $types = @('oak','spruce','birch','jungle','acacia','dark_oak')
        if ($damage -ge 0 -and $damage -lt $types.Count) { $renamed = 'minecraft:' + $types[$damage] + '_planks' }
    } elseif ($id -eq 'minecraft:log') {
        $types = @('oak','spruce','birch','jungle')
        if (($damage -band 3) -lt $types.Count) { $renamed = 'minecraft:' + $types[$damage -band 3] + '_log' }
    } elseif ($id -eq 'minecraft:log2') {
        $types = @('acacia','dark_oak')
        if (($damage -band 1) -lt $types.Count) { $renamed = 'minecraft:' + $types[$damage -band 1] + '_log' }
    } elseif ($id -eq 'minecraft:wool') {
        $colours = @('white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black')
        if ($damage -ge 0 -and $damage -lt $colours.Count) { $renamed = 'minecraft:' + $colours[$damage] + '_wool' }
    } elseif ($id -eq 'minecraft:stained_hardened_clay') {
        $colours = @('white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black')
        if ($damage -ge 0 -and $damage -lt $colours.Count) { $renamed = 'minecraft:' + $colours[$damage] + '_terracotta' }
    } elseif ($id -eq 'minecraft:stained_glass' -or $id -eq 'minecraft:stained_glass_pane' -or $id -eq 'minecraft:carpet') {
        $colours = @('white','orange','magenta','light_blue','yellow','lime','pink','gray','light_gray','cyan','purple','blue','brown','green','red','black')
        if ($damage -ge 0 -and $damage -lt $colours.Count) {
            $tail = if ($id -eq 'minecraft:stained_glass') {'_stained_glass'} elseif ($id -eq 'minecraft:stained_glass_pane') {'_stained_glass_pane'} else {'_carpet'}
            $renamed = 'minecraft:' + $colours[$damage] + $tail
        }
    } elseif ($id -eq 'minecraft:stonebrick') {
        $renamed = @('minecraft:stone_bricks','minecraft:mossy_stone_bricks','minecraft:cracked_stone_bricks','minecraft:chiseled_stone_bricks')[$damage]
    } elseif ($id -eq 'minecraft:sand') {
        $renamed = if ($damage -eq 1) { 'minecraft:red_sand' } else { 'minecraft:sand' }
    } elseif ($id -eq 'minecraft:sapling') {
        $types = @('oak','spruce','birch','jungle','acacia','dark_oak')
        if ($damage -ge 0 -and $damage -lt $types.Count) { $renamed = 'minecraft:' + $types[$damage] + '_sapling' }
    } elseif ($id -eq 'minecraft:leaves') {
        $types = @('oak','spruce','birch','jungle')
        if (($damage -band 3) -lt $types.Count) { $renamed = 'minecraft:' + $types[$damage -band 3] + '_leaves' }
    } elseif ($id -eq 'minecraft:leaves2') {
        $types = @('acacia','dark_oak')
        if (($damage -band 1) -lt $types.Count) { $renamed = 'minecraft:' + $types[$damage -band 1] + '_leaves' }
    } elseif ($id -eq 'minecraft:wooden_slab') {
        $types = @('oak','spruce','birch','jungle','acacia','dark_oak')
        if (($damage -band 7) -lt $types.Count) { $renamed = 'minecraft:' + $types[$damage -band 7] + '_slab' }
    } elseif ($id -eq 'minecraft:red_flower') {
        $flowers = @('poppy','blue_orchid','allium','azure_bluet','red_tulip','orange_tulip','white_tulip','pink_tulip','oxeye_daisy')
        if ($damage -ge 0 -and $damage -lt $flowers.Count) { $renamed = 'minecraft:' + $flowers[$damage] }
    } elseif ($id -eq 'minecraft:skull') {
        $renamed = switch ($damage) {
            0 { 'minecraft:skeleton_skull' }
            1 { 'minecraft:wither_skeleton_skull' }
            2 { 'minecraft:zombie_head' }
            3 { 'minecraft:player_head' }
            4 { 'minecraft:creeper_head' }
            default { 'minecraft:skeleton_skull' }
        }
    } elseif ($id -eq 'minecraft:quartz_block') {
        $renamed = switch ($damage) { 1 {'minecraft:chiseled_quartz_block'} 2 {'minecraft:quartz_pillar'} default {'minecraft:quartz_block'} }
    }
    return [pscustomobject]@{ Id=$renamed; Variant=$variant; Source="$id@$damage/$name" }
}

function Resolve-LegacyStack([object]$Stack) {
    if ($null -eq $Stack -or -not ($Stack.id -is [string])) { return @() }
    if (-not $Stack.id.StartsWith('hbm:')) { return @(Resolve-VanillaInput $Stack) }

    $id = Resolve-ModernOutput $Stack
    $variant = Get-ExpectedVariant $Stack
    $base = Get-LegacyBasePath $Stack
    $unlocalized = Get-UnlocalizedPath $Stack
    $suffix = if ($unlocalized.StartsWith($base + '.')) { $unlocalized.Substring($base.Length + 1) } else { '' }

    # Prefer the canonical item that is actually registered.  Only fall back to
    # a flattened unlocalized-name candidate when the direct target does not
    # exist; this avoids accepting two ambiguous modern identities for one old
    # metadata value.
    if ($currentItems.ContainsKey($id)) {
        return @([pscustomobject]@{Id=$id;Variant=$(if([int]$Stack.damage -eq 32767){'*'}else{$variant});Source="$($Stack.id)@$($Stack.damage)"})
    }
    $flattened = if ($suffix) { 'reinhardtshbm:' + $base + '_' + ($suffix -replace '\.','_') } else { '-' }
    if ($flattened -ne '-' -and $currentItems.ContainsKey($flattened)) {
        return @([pscustomobject]@{Id=$flattened;Variant='-';Source="$($Stack.id)@$($Stack.damage)"})
    }
    $unlocalizedId = if ($unlocalized) { 'reinhardtshbm:' + ($unlocalized -replace '\.','_') } else { '-' }
    if ($unlocalizedId -ne '-' -and $currentItems.ContainsKey($unlocalizedId)) {
        return @([pscustomobject]@{Id=$unlocalizedId;Variant='-';Source="$($Stack.id)@$($Stack.damage)"})
    }
    return @([pscustomobject]@{Id=$id;Variant=$(if([int]$Stack.damage -eq 32767){'*'}else{$variant});Source="$($Stack.id)@$($Stack.damage)"})
}

$oreFallbacks = @{
    ingotNetherBrick = 'minecraft:nether_brick'
    # MineralRecipes line 447 misspells the registered ore key as
    # "Pluonium".  Preserve the intended Pu-240 composition instead of
    # reproducing an uncraftable upstream typo.
    nuggetPluonium240 = 'hbm:item.nugget_pu240'
    container1000water = 'minecraft:water_bucket'
    container1000lava = 'minecraft:lava_bucket'
}

$containerFluidFallbacks = @{
    container1000aromatics = 'aromatics'
    container1000diesel = 'diesel'
    container1000heatingoil = 'heatingoil'
    container1000kerosene = 'kerosene'
    container1000lubricant = 'lubricant'
    container1000nitroglycerin = 'nitroglycerin'
    container1000petroleum = 'petroleum'
    container1000sulfuricacid = 'sulfuric_acid'
    container1000tritium = 'tritium'
    container1000unsaturateds = 'unsaturateds'
    container1000watz = 'watz'
}

$barrelFluidFallbacks = @{
    container16000heatingoil = 'heatingoil'
    container16000tritium = 'tritium'
}

function Get-LegacyLeaves([object]$Ingredient) {
    if ($null -eq $Ingredient) { return @() }
    $properties = @($Ingredient.PSObject.Properties.Name)
    if ($properties -contains 'id') { return @($Ingredient) }
    if ($properties -contains 'values') {
        $leaves = [System.Collections.Generic.List[object]]::new()
        foreach ($value in @($Ingredient.values)) {
            foreach ($leaf in @(Get-LegacyLeaves $value)) { $leaves.Add($leaf) }
        }
        if ($leaves.Count -eq 0 -and $properties -contains 'oreNames') {
            foreach ($oreName in @($Ingredient.oreNames)) {
                if ($oreFallbacks.ContainsKey([string]$oreName)) {
                    $leaves.Add([pscustomobject]@{ id=$oreFallbacks[[string]$oreName]; count=1; damage=0; unlocalizedName=[string]$oreName })
                } elseif ($containerFluidFallbacks.ContainsKey([string]$oreName)) {
                    $fluid = $containerFluidFallbacks[[string]$oreName]
                    $leaves.Add([pscustomobject]@{ id='hbm:item.fluid_tank_full'; count=1; damage=0; unlocalizedName=('item.fluid_tank_full.' + $fluid) })
                } elseif ($barrelFluidFallbacks.ContainsKey([string]$oreName)) {
                    $fluid = $barrelFluidFallbacks[[string]$oreName]
                    $leaves.Add([pscustomobject]@{ id='hbm:item.fluid_barrel_full'; count=1; damage=0; unlocalizedName=('item.fluid_barrel_full.' + $fluid) })
                }
            }
        }
        return @($leaves)
    }
    return @()
}

function Get-LegacySlots([object]$Recipe) {
    $inputs = @($Recipe.inputs)
    if ($Recipe.class -like '*Shapeless*' -and $inputs.Count -eq 1 -and $null -ne $inputs[0] -and
        @($inputs[0].PSObject.Properties.Name) -contains 'values' -and
        -not (@($inputs[0].PSObject.Properties.Name) -contains 'oreNames')) {
        return @($inputs[0].values)
    }
    return $inputs
}

function Get-NormalizedLegacyShaped([object]$Recipe) {
    $width = [int]$Recipe.width
    $height = [int]$Recipe.height
    $source = @($Recipe.inputs)
    $minX = $width
    $minY = $height
    $maxX = -1
    $maxY = -1
    for ($y = 0; $y -lt $height; $y++) {
        for ($x = 0; $x -lt $width; $x++) {
            $index = $y * $width + $x
            if ($index -ge $source.Count -or $null -eq $source[$index]) { continue }
            if ($x -lt $minX) { $minX = $x }
            if ($x -gt $maxX) { $maxX = $x }
            if ($y -lt $minY) { $minY = $y }
            if ($y -gt $maxY) { $maxY = $y }
        }
    }
    if ($maxX -lt 0 -or $maxY -lt 0) {
        return [pscustomobject]@{ Width=0; Height=0; Slots=@() }
    }
    $normalizedWidth = $maxX - $minX + 1
    $normalizedHeight = $maxY - $minY + 1
    $normalized = [System.Collections.Generic.List[object]]::new()
    for ($y = $minY; $y -le $maxY; $y++) {
        for ($x = $minX; $x -le $maxX; $x++) {
            $index = $y * $width + $x
            $normalized.Add($(if ($index -lt $source.Count) { $source[$index] } else { $null }))
        }
    }
    return [pscustomobject]@{ Width=$normalizedWidth; Height=$normalizedHeight; Slots=@($normalized) }
}

function Test-LegacyIsShaped([object]$Recipe) {
    return $Recipe.class -like '*Shaped*' -or
        $Recipe.class -ceq 'com.hbm.crafting.handlers.ContainerUpgradeCraftingHandler'
}

function Test-StackRoute([object]$Expected, [object[]]$CurrentRoutes) {
    return @($CurrentRoutes | Where-Object {
        $_.Id -ceq $Expected.Id -and
            ($Expected.Variant -eq '*' -or $_.Variant -eq '*' -or $_.Variant -ceq $Expected.Variant)
    }).Count -gt 0
}

function Test-IngredientAtSlot([object]$LegacyIngredient, [object]$Current, [int]$Index) {
    if (-not $Current.Inputs.ContainsKey($Index)) { return $false }
    $currentRoutes = @($Current.Inputs[$Index])
    $leaves = @(Get-LegacyLeaves $LegacyIngredient)
    if ($leaves.Count -eq 0) { return $false }
    foreach ($leaf in $leaves) {
        $mapped = @(Resolve-LegacyStack $leaf)
        if ($mapped.Count -eq 0) { return $false }
        if ([int]$leaf.damage -eq 32767 -and $mapped.Count -gt 1) {
            foreach ($route in $mapped) {
                if (-not (Test-StackRoute $route $currentRoutes)) { return $false }
            }
        } elseif (@($mapped | Where-Object { Test-StackRoute $_ $currentRoutes }).Count -eq 0) {
            return $false
        }
    }
    return $true
}

function Test-ShapelessAssignment([object[]]$Slots, [object]$Current, [int]$Position, [System.Collections.Generic.HashSet[int]]$Used) {
    if ($Position -ge $Slots.Count) { return $true }
    for ($index=0; $index -lt $Current.IngredientCount; $index++) {
        if ($Used.Contains($index)) { continue }
        if (-not (Test-IngredientAtSlot $Slots[$Position] $Current $index)) { continue }
        [void]$Used.Add($index)
        if (Test-ShapelessAssignment $Slots $Current ($Position + 1) $Used) { return $true }
        [void]$Used.Remove($index)
    }
    return $false
}

function Test-LegacyShape([object]$Legacy, [object]$Current) {
    if (Test-LegacyIsShaped $Legacy) {
        $normalized = Get-NormalizedLegacyShaped $Legacy
        if ($Current.Shape -ceq 'SHAPED') {
            return $Current.Width -eq $normalized.Width -and $Current.Height -eq $normalized.Height
        }
        return $normalized.Width -eq 1 -and $normalized.Height -eq 1 -and
            $Current.Shape -ceq 'SHAPELESS' -and $Current.IngredientCount -eq 1
    }
    if ($Legacy.class -like '*Shapeless*') {
        $count = @(Get-LegacySlots $Legacy).Count
        if ($Current.Shape -ceq 'SHAPELESS') { return $Current.IngredientCount -eq $count }
        return $count -eq 1 -and $Current.Shape -ceq 'SHAPED' -and $Current.Width -eq 1 -and $Current.Height -eq 1
    }
    return $Current.Shape -ceq 'SPECIAL'
}

function Test-LegacyInputs([object]$Legacy, [object]$Current) {
    if (Test-LegacyIsShaped $Legacy) {
        $normalized = Get-NormalizedLegacyShaped $Legacy
        $slots = @($normalized.Slots)
        if ($Current.Shape -ceq 'SHAPELESS') {
            return $slots.Count -eq 1 -and
                (Test-ShapelessAssignment $slots $Current 0 ([System.Collections.Generic.HashSet[int]]::new()))
        }
        if ($slots.Count -ne $Current.Width * $Current.Height) { return $false }
        for ($index=0; $index -lt $slots.Count; $index++) {
            if ($null -eq $slots[$index]) {
                if ($Current.Inputs.ContainsKey($index)) { return $false }
            } elseif (-not (Test-IngredientAtSlot $slots[$index] $Current $index)) { return $false }
        }
        return $true
    }
    if ($Legacy.class -like '*Shapeless*') {
        $slots = @(Get-LegacySlots $Legacy)
        if ($Current.Shape -ceq 'SHAPED') {
            return $slots.Count -eq 1 -and (Test-IngredientAtSlot $slots[0] $Current 0)
        }
        return Test-ShapelessAssignment $slots $Current 0 ([System.Collections.Generic.HashSet[int]]::new())
    }
    return $true
}

function Get-LegacyIngredientRoutes([object]$LegacyIngredient) {
    $routes = [System.Collections.Generic.List[object]]::new()
    foreach ($leaf in @(Get-LegacyLeaves $LegacyIngredient)) {
        foreach ($mapped in @(Resolve-LegacyStack $leaf)) {
            $routes.Add($mapped)
        }
    }
    return @($routes)
}

function Test-CurrentRouteWithinLegacy([object]$CurrentRoute, [object[]]$LegacyRoutes) {
    return @($LegacyRoutes | Where-Object {
        $_.Id -ceq $CurrentRoute.Id -and
            ($_.Variant -eq '*' -or
             ($_.Variant -eq '-' -and $CurrentRoute.Variant -eq '*') -or
             $_.Variant -ceq $CurrentRoute.Variant)
    }).Count -gt 0
}

function Test-CurrentIngredientWithinLegacy([object]$LegacyIngredient, [object]$Current, [int]$CurrentIndex) {
    if (-not $Current.Inputs.ContainsKey($CurrentIndex)) { return $false }
    $legacyRoutes = @(Get-LegacyIngredientRoutes $LegacyIngredient)
    if ($legacyRoutes.Count -eq 0) { return $false }
    foreach ($currentRoute in @($Current.Inputs[$CurrentIndex])) {
        if (-not (Test-CurrentRouteWithinLegacy $currentRoute $legacyRoutes)) { return $false }
    }
    return $true
}

function Test-ReverseShapelessAssignment(
    [object[]]$LegacySlots,
    [object]$Current,
    [int]$CurrentPosition,
    [System.Collections.Generic.HashSet[int]]$UsedLegacySlots
) {
    if ($CurrentPosition -ge $Current.IngredientCount) { return $true }
    for ($legacyIndex = 0; $legacyIndex -lt $LegacySlots.Count; $legacyIndex++) {
        if ($UsedLegacySlots.Contains($legacyIndex)) { continue }
        if (-not (Test-CurrentIngredientWithinLegacy $LegacySlots[$legacyIndex] $Current $CurrentPosition)) { continue }
        [void]$UsedLegacySlots.Add($legacyIndex)
        if (Test-ReverseShapelessAssignment $LegacySlots $Current ($CurrentPosition + 1) $UsedLegacySlots) { return $true }
        [void]$UsedLegacySlots.Remove($legacyIndex)
    }
    return $false
}

function Test-CurrentInputsWithinLegacy([object]$Legacy, [object]$Current) {
    if (-not (Test-LegacyShape $Legacy $Current)) { return $false }
    if (Test-LegacyIsShaped $Legacy) {
        $normalized = Get-NormalizedLegacyShaped $Legacy
        $slots = @($normalized.Slots)
        if ($Current.Shape -ceq 'SHAPELESS') {
            return $slots.Count -eq 1 -and
                (Test-CurrentIngredientWithinLegacy $slots[0] $Current 0)
        }
        if ($slots.Count -ne $Current.IngredientCount) { return $false }
        for ($index = 0; $index -lt $slots.Count; $index++) {
            if ($null -eq $slots[$index]) {
                if ($Current.Inputs.ContainsKey($index)) { return $false }
            } elseif (-not (Test-CurrentIngredientWithinLegacy $slots[$index] $Current $index)) {
                return $false
            }
        }
        return $true
    }
    if ($Legacy.class -like '*Shapeless*') {
        $slots = @(Get-LegacySlots $Legacy)
        if ($Current.Shape -ceq 'SHAPED') {
            return $slots.Count -eq 1 -and
                (Test-CurrentIngredientWithinLegacy $slots[0] $Current 0)
        }
        return Test-ReverseShapelessAssignment $slots $Current 0 ([System.Collections.Generic.HashSet[int]]::new())
    }
    return $false
}

function Format-LegacyIngredient([object]$Ingredient) {
    if ($null -eq $Ingredient) { return '_' }
    $routes = [System.Collections.Generic.List[string]]::new()
    foreach ($leaf in @(Get-LegacyLeaves $Ingredient)) {
        foreach ($mapped in @(Resolve-LegacyStack $leaf)) {
            $routes.Add("$($mapped.Id)[$($mapped.Variant)]")
        }
    }
    $routeText = (@($routes | Sort-Object -Unique) -join '|')
    $properties = @($Ingredient.PSObject.Properties.Name)
    if ($properties -contains 'oreNames') {
        return '#' + (@($Ingredient.oreNames) -join '|') + '=>{' + $routeText + '}'
    }
    return '{' + $routeText + '}'
}

function Format-LegacyInputs([object]$Legacy) {
    if (Test-LegacyIsShaped $Legacy) {
        $normalized = Get-NormalizedLegacyShaped $Legacy
        $slots = @($normalized.Slots | ForEach-Object { Format-LegacyIngredient $_ })
        return "SHAPED:$($normalized.Width)x$($normalized.Height):" + ($slots -join ',')
    }
    if ($Legacy.class -like '*Shapeless*') {
        $slots = @(Get-LegacySlots $Legacy | ForEach-Object { Format-LegacyIngredient $_ } | Sort-Object)
        return "SHAPELESS:$($slots.Count):" + ($slots -join ',')
    }
    return "SPECIAL:$($Legacy.class)"
}

function Format-CurrentIngredient([object]$Current, [int]$Index) {
    if (-not $Current.Inputs.ContainsKey($Index)) { return '_' }
    $routes = @($Current.Inputs[$Index] | ForEach-Object { "$($_.Id)[$($_.Variant)]" } | Sort-Object -Unique)
    return '{' + ($routes -join '|') + '}'
}

function Format-CurrentInputs([object]$Current) {
    if ($Current.Shape -ceq 'SHAPED') {
        $slots = for ($index=0; $index -lt $Current.IngredientCount; $index++) {
            Format-CurrentIngredient $Current $index
        }
        return "SHAPED:$($Current.Width)x$($Current.Height):" + (@($slots) -join ',')
    }
    if ($Current.Shape -ceq 'SHAPELESS') {
        $slots = for ($index=0; $index -lt $Current.IngredientCount; $index++) {
            Format-CurrentIngredient $Current $index
        }
        return "SHAPELESS:$($Current.IngredientCount):" + ((@($slots) | Sort-Object) -join ',')
    }
    return "$($Current.Shape):$($Current.Class)"
}

function Get-RecipeDisposition([object]$Recipe) {
    if ($Recipe.class -in @(
        'com.hbm.crafting.handlers.RBMKFuelCraftingHandler',
        'com.hbm.crafting.handlers.MKUCraftingHandler',
        'com.hbm.crafting.handlers.CargoShellCraftingHandler',
        'com.hbm.crafting.handlers.ScrapsCraftingHandler',
        'com.hbm.crafting.handlers.GrenadeCraftingHandler'
    )) {
        return 'DYNAMIC'
    }
    # The latest legacy table registers the same pink-plank stair shape twice:
    # recipe 40 yields four and appears first, while recipe 511 uses wildcard
    # damage and yields six.  The 1.7.10 manager resolves the first matching
    # recipe, so the latter is unreachable for the only pink-plank metadata.
    if ([int]$Recipe.index -eq 511) { return 'SHADOWED_LEGACY_DUPLICATE' }
    # Both recipes require runtime inspection of fluid/item components and
    # container remainders; their custom serializers are the direct modern
    # equivalents of these legacy registrations.
    if ([int]$Recipe.index -in @(158, 1371)) { return 'DYNAMIC' }
    if ($null -eq $Recipe.output) {
        if ($Recipe.class -in @(
            'com.hbm.crafting.handlers.RBMKFuelCraftingHandler',
            'com.hbm.crafting.handlers.MKUCraftingHandler',
            'com.hbm.crafting.handlers.CargoShellCraftingHandler',
            'com.hbm.crafting.handlers.ScrapsCraftingHandler',
            'com.hbm.crafting.handlers.GrenadeCraftingHandler'
        )) { return 'DYNAMIC' }
        return 'MISSING'
    }

    $base = Get-LegacyBasePath $Recipe.output
    if (Test-RecipeInputId $Recipe 'hbm:item.ore_byproduct') { return 'OBSOLETE_METADATA' }
    if ([int]$Recipe.index -in @(1915, 1965)) { return 'VANILLA_REPLACEMENT' }
    if ($base -eq 'fluid_duct') { return 'DYNAMIC' }
    if ($base -in @('inf_water', 'inf_water_mk2')) { return 'CONFIG_GATED' }
    if ($base -match '^(depth_|machine_converter_(he_rf|rf_he)$|obj_tester$)') { return 'RETIRED_SYSTEM' }
    if ($base -match '^(cart$|rail_wood$|rail_highspeed$|rail_booster$)') { return 'RETIRED_SYSTEM' }
    if ($base -match '^(gun_|weapon_mod_|ammo_bag$|ammo_container$|ammo_fireext$|ammo_secret$|casing_bag$|part_grip$|part_stock$|weaponized_starblaster_cell$|ballistic_gauntlet$|gun_kit_)') {
        return 'RETIRED_SYSTEM'
    }
    if ($base -in @('ammo_standard', 'casing')) { return 'RETIRED_SYSTEM' }
    return ''
}

$rows = [System.Collections.Generic.List[object]]::new()
$usedCurrentRecipes = [System.Collections.Generic.HashSet[string]]::new()
foreach ($legacy in $legacyRecipes) {
    $disposition = Get-RecipeDisposition $legacy
    $modernId = if ($null -ne $legacy.output) { Resolve-ModernOutput $legacy.output } else { '-' }
    $legacyCount = if ($null -ne $legacy.output) { [int]$legacy.output.count } else { 0 }
    $expectedVariant = if ($null -ne $legacy.output) { Get-ExpectedVariant $legacy.output } else { '-' }
    $matches = if ($modernId -ne '-' -and $craftingOutputs.ContainsKey($modernId)) {
        @($craftingOutputs[$modernId])
    } else { @() }
    $exactCount = @($matches | Where-Object {
        $_.Count -eq $legacyCount -and ($expectedVariant -eq '-' -or $_.Variant -ceq $expectedVariant)
    })

    $semanticMatches = @($exactCount | Where-Object {
        $currentRecipes.ContainsKey($_.Recipe) -and
        (Test-LegacyShape $legacy $currentRecipes[$_.Recipe]) -and
        (Test-LegacyInputs $legacy $currentRecipes[$_.Recipe])
    })

    if (-not $disposition) {
        if ($semanticMatches.Count -gt 0) {
            $unused = @($semanticMatches | Where-Object { -not $usedCurrentRecipes.Contains($_.Recipe) } | Sort-Object Recipe)
            $selected = if ($unused.Count -gt 0) { $unused[0] } else { $semanticMatches | Sort-Object Recipe | Select-Object -First 1 }
            if ($unused.Count -gt 0) { [void]$usedCurrentRecipes.Add($selected.Recipe) }
            $oldBase = Get-LegacyBasePath $legacy.output
            $directId = if ($legacy.output.id.StartsWith('hbm:')) { 'reinhardtshbm:' + $oldBase } else { [string]$legacy.output.id }
            if ($unused.Count -eq 0) { $disposition = 'COALESCED_IDENTICAL' }
            else { $disposition = if ($modernId -ceq $directId) { 'EXACT_DIRECT' } else { 'EXACT_FLATTENED' } }
        } elseif ($matches.Count -gt 0) {
            if ($exactCount.Count -eq 0) { $disposition = 'COUNT_OR_VARIANT_MISMATCH' }
            elseif (@($exactCount | Where-Object { Test-LegacyShape $legacy $currentRecipes[$_.Recipe] }).Count -eq 0) { $disposition = 'SHAPE_MISMATCH' }
            else { $disposition = 'INPUT_MISMATCH' }
        } else {
            $disposition = 'MISSING'
        }
    }

    $rows.Add([pscustomobject]@{
        Index = [int]$legacy.index
        Class = [string]$legacy.class
        Disposition = $disposition
        LegacyId = if ($null -ne $legacy.output) { [string]$legacy.output.id } else { '-' }
        LegacyName = if ($null -ne $legacy.output) { [string]$legacy.output.unlocalizedName } else { '-' }
        Damage = if ($null -ne $legacy.output) { [int]$legacy.output.damage } else { 0 }
        Count = $legacyCount
        ExpectedVariant = $expectedVariant
        ModernId = $modernId
        SemanticMatches = (($semanticMatches | Select-Object -ExpandProperty Recipe) -join ';')
        ModernOutputs = (($matches | ForEach-Object { "$($_.Recipe)x$($_.Count)[$($_.Variant)]" }) -join ';')
        LegacyInputs = Format-LegacyInputs $legacy
        CurrentInputs = (($exactCount | ForEach-Object {
            if ($currentRecipes.ContainsKey($_.Recipe)) {
                "$($_.Recipe)=" + (Format-CurrentInputs $currentRecipes[$_.Recipe])
            }
        }) -join ';')
    })
}

$summary = @($rows | Group-Object Disposition | Sort-Object Name)
$problems = @($rows | Where-Object { $_.Disposition -in @('MISSING', 'COUNT_OR_VARIANT_MISMATCH', 'SHAPE_MISMATCH', 'INPUT_MISMATCH') })
$reviewedDynamicRecipes = [System.Collections.Generic.HashSet[string]]::new([System.StringComparer]::Ordinal)
@(
    'reinhardtshbm:fluid_duct_retype',
    'reinhardtshbm:rbmk_fuel_disassembly',
    'reinhardtshbm:mku',
    'reinhardtshbm:ammo_arty_cargo_fill',
    'reinhardtshbm:scraps_split',
    'reinhardtshbm:universal_grenade'
    'reinhardtshbm:conveyor_express'
    'reinhardtshbm:bdcl'
) | ForEach-Object { [void]$reviewedDynamicRecipes.Add($_) }
$currentHbmCrafting = @($currentRecipes.Values | Where-Object {
    $_.Type -ceq 'minecraft:crafting' -and $_.Id.StartsWith('reinhardtshbm:')
} | Sort-Object Id)
$currentWithoutExactLegacyMatch = @($currentHbmCrafting | Where-Object {
    -not $usedCurrentRecipes.Contains($_.Id) -and -not $reviewedDynamicRecipes.Contains($_.Id)
})
$legacyOutputSignatures = [System.Collections.Generic.HashSet[string]]::new([System.StringComparer]::Ordinal)
$legacyOutputVariants = [System.Collections.Generic.HashSet[string]]::new([System.StringComparer]::Ordinal)
$legacyOutputItems = [System.Collections.Generic.HashSet[string]]::new([System.StringComparer]::Ordinal)
$legacyByOutputSignature = @{}
$legacyByOutputVariant = @{}
$legacyByOutputItem = @{}
foreach ($legacy in $legacyRecipes) {
    if ($null -eq $legacy.output) { continue }
    $legacyModernId = Resolve-ModernOutput $legacy.output
    $legacyVariant = Get-ExpectedVariant $legacy.output
    $variantKey = "$legacyModernId|$legacyVariant"
    $signatureKey = "$legacyModernId|$([int]$legacy.output.count)|$legacyVariant"
    [void]$legacyOutputItems.Add($legacyModernId)
    [void]$legacyOutputVariants.Add($variantKey)
    [void]$legacyOutputSignatures.Add($signatureKey)
    foreach ($entry in @(
        [pscustomobject]@{Map=$legacyByOutputSignature;Key=$signatureKey},
        [pscustomobject]@{Map=$legacyByOutputVariant;Key=$variantKey},
        [pscustomobject]@{Map=$legacyByOutputItem;Key=$legacyModernId}
    )) {
        if (-not $entry.Map.ContainsKey($entry.Key)) {
            $entry.Map[$entry.Key] = [System.Collections.Generic.List[object]]::new()
        }
        $entry.Map[$entry.Key].Add($legacy)
    }
}

function Get-ReverseInputRelation([object]$Current, [object[]]$Candidates) {
    $relations = [System.Collections.Generic.List[object]]::new()
    foreach ($legacy in $Candidates) {
        $shapeMatches = Test-LegacyShape $legacy $Current
        $legacyWithinCurrent = $shapeMatches -and (Test-LegacyInputs $legacy $Current)
        $currentWithinLegacy = $shapeMatches -and (Test-CurrentInputsWithinLegacy $legacy $Current)
        $relation = if ($legacyWithinCurrent -and $currentWithinLegacy) { 'EQUIVALENT_INPUTS' }
            elseif ($currentWithinLegacy) { 'CURRENT_INPUT_SUBSET' }
            elseif ($legacyWithinCurrent) { 'CURRENT_COMPATIBILITY_SUPERSET' }
            elseif ($shapeMatches) { 'ALTERNATE_INPUTS' }
            else { 'ALTERNATE_SHAPE_OR_INPUTS' }
        $relations.Add([pscustomobject]@{Legacy=$legacy;Relation=$relation})
    }
    $priority = @(
        'EQUIVALENT_INPUTS',
        'CURRENT_INPUT_SUBSET',
        'CURRENT_COMPATIBILITY_SUPERSET',
        'ALTERNATE_INPUTS',
        'ALTERNATE_SHAPE_OR_INPUTS'
    )
    foreach ($name in $priority) {
        $matches = @($relations | Where-Object Relation -ceq $name)
        if ($matches.Count -gt 0) {
            return [pscustomobject]@{
                Relation=$name
                LegacyIndices=(@($matches | ForEach-Object { [int]$_.Legacy.index } | Sort-Object -Unique) -join ',')
                LegacyInputs=(@($matches | ForEach-Object {
                    "#$([int]$_.Legacy.index)=" + (Format-LegacyInputs $_.Legacy)
                } | Sort-Object -Unique) -join ' || ')
            }
        }
    }
    return [pscustomobject]@{Relation='NO_LEGACY_INPUT_CANDIDATE';LegacyIndices='-';LegacyInputs='-'}
}

$currentReviewRows = @($currentWithoutExactLegacyMatch | ForEach-Object {
    $signature = "$($_.OutputId)|$($_.OutputCount)|$($_.OutputVariant)"
    $variantKey = "$($_.OutputId)|$($_.OutputVariant)"
    if ($legacyOutputSignatures.Contains($signature)) {
        $outputCategory = 'SAME_LEGACY_OUTPUT_SIGNATURE'
        $inputRelation = Get-ReverseInputRelation $_ @($legacyByOutputSignature[$signature])
        $disposition = switch ($inputRelation.Relation) {
            'EQUIVALENT_INPUTS' { 'REDUNDANT_EXACT_ROUTE' }
            'CURRENT_INPUT_SUBSET' { 'FLATTENED_OR_COMPATIBILITY_SUBSET' }
            'CURRENT_COMPATIBILITY_SUPERSET' { 'COMPATIBILITY_WIDENING' }
            default { 'ALTERNATE_COST_OR_SHAPE' }
        }
    } elseif ($legacyOutputVariants.Contains($variantKey)) {
        $outputCategory = 'LEGACY_OUTPUT_DIFFERENT_COUNT'
        $inputRelation = Get-ReverseInputRelation $_ @($legacyByOutputVariant[$variantKey])
        $disposition = 'OUTPUT_COUNT_CHANGED'
    } elseif ($legacyOutputItems.Contains($_.OutputId)) {
        $outputCategory = 'LEGACY_OUTPUT_DIFFERENT_VARIANT'
        $inputRelation = Get-ReverseInputRelation $_ @($legacyByOutputItem[$_.OutputId])
        $disposition = 'OUTPUT_VARIANT_CHANGED'
    } else {
        $outputCategory = 'MODERN_ONLY_OUTPUT'
        $inputRelation = [pscustomobject]@{Relation='NO_LEGACY_OUTPUT';LegacyIndices='-';LegacyInputs='-'}
        $disposition = 'MODERN_ONLY_OUTPUT'
    }
    [pscustomobject]@{
        Current=$_
        OutputCategory=$outputCategory
        InputRelation=$inputRelation.Relation
        LegacyIndices=$inputRelation.LegacyIndices
        LegacyInputs=$inputRelation.LegacyInputs
        Disposition=$disposition
    }
})
$currentReviewSummary = @($currentReviewRows | Group-Object Disposition | Sort-Object Name)
$lines = [System.Collections.Generic.List[string]]::new()
$lines.Add('Latest-upstream complete crafting recipe audit')
$lines.Add("Reference commit: $referenceCommit")
$lines.Add("Legacy registrations: $($legacyRecipes.Count)")
$lines.Add("Runtime crafting outputs: $((@($craftingOutputs.Values | ForEach-Object { $_ }).Count))")
$lines.Add("Current HBM crafting registrations: $($currentHbmCrafting.Count)")
$lines.Add("Current recipes consumed by an exact legacy semantic match: $($usedCurrentRecipes.Count)")
$lines.Add("Reviewed current dynamic recipes: $($reviewedDynamicRecipes.Count)")
$lines.Add("Current HBM crafting recipes without an exact legacy semantic match: $($currentWithoutExactLegacyMatch.Count)")
foreach ($group in $currentReviewSummary) { $lines.Add("  $($group.Name): $($group.Count)") }
$lines.Add('')
$lines.Add('Classification totals:')
foreach ($group in $summary) { $lines.Add("  $($group.Name): $($group.Count)") }
$lines.Add('')
$lines.Add("Unresolved mismatches: $($problems.Count)")
foreach ($row in $problems) {
        $lines.Add("  [$($row.Disposition)] legacy#$($row.Index) $($row.LegacyId) name=$($row.LegacyName) damage=$($row.Damage) count=$($row.Count) variant=$($row.ExpectedVariant) -> $($row.ModernId); semantic=$($row.SemanticMatches); current=$($row.ModernOutputs); oldInputs=$($row.LegacyInputs); currentInputs=$($row.CurrentInputs)")
}
$lines.Add('')
$lines.Add('Current HBM crafting recipes without an exact legacy semantic match:')
foreach ($review in $currentReviewRows) {
    $current = $review.Current
    $lines.Add("  [$($review.Disposition)] $($current.Id): outputCategory=$($review.OutputCategory); relation=$($review.InputRelation); legacy=$($review.LegacyIndices); output=$($current.OutputId)x$($current.OutputCount)[$($current.OutputVariant)]; shape=$($current.Shape); class=$($current.Class); inputs=$(Format-CurrentInputs $current); legacyInputs=$($review.LegacyInputs)")
}
$lines.Add('')
$lines.Add('All classifications:')
foreach ($row in $rows) {
    $lines.Add("  [$($row.Disposition)] legacy#$($row.Index) $($row.LegacyId) name=$($row.LegacyName) damage=$($row.Damage) count=$($row.Count) variant=$($row.ExpectedVariant) -> $($row.ModernId); semantic=$($row.SemanticMatches); current=$($row.ModernOutputs)")
}

$outputFile = [System.IO.Path]::GetFullPath($OutputReport)
[System.IO.Directory]::CreateDirectory([System.IO.Path]::GetDirectoryName($outputFile)) | Out-Null
[System.IO.File]::WriteAllLines($outputFile, $lines, [System.Text.UTF8Encoding]::new($false))
Write-Host "Crafting recipe audit: $($legacyRecipes.Count) legacy registrations, $($problems.Count) unresolved mismatch(es). Report: $outputFile"

if ($FailOnMismatch -and $problems.Count -gt 0) {
    throw "Crafting recipe audit failed with $($problems.Count) unresolved mismatch(es); see $outputFile"
}
