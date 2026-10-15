param(
    [string]$ConstructionSnapshot = "gradle/verification/latest-upstream-anvil-construction-recipes.json",
    [string]$SmithingSnapshot = "gradle/verification/latest-upstream-anvil-smithing-recipes.json",
    [string]$RuntimeReport = "run-recipe-audit/recipe-audit.tsv",
    [string]$OutputReport = "build/reports/latest-upstream-anvil-recipes.txt",
    [switch]$FailOnMismatch
)

$ErrorActionPreference = 'Stop'
$referenceCommit = '608fec4a83a1846864f0d7871f26408aabd3b5fc'
$constructionHash = '359868EC6AF9B90E66FBBE45AE21923DA7A2E71B1B04793AB84ECF60C8317BA6'
$smithingHash = 'A7C412C8919A2F0141AFC49095DCC672FF6B83C65EA42550E6317CC12B679F45'

function Assert-Snapshot([string]$Path, [string]$ExpectedHash, [int]$ExpectedCount) {
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) { throw "Missing exact legacy snapshot: $Path" }
    $hash = (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash
    if ($hash -cne $ExpectedHash) { throw "Snapshot $Path has SHA256 $hash, expected $ExpectedHash" }
    $snapshot = Get-Content -LiteralPath $Path -Raw | ConvertFrom-Json
    if ($snapshot.referenceCommit -cne $referenceCommit) {
        throw "Snapshot $Path references $($snapshot.referenceCommit), expected $referenceCommit"
    }
    if ([int]$snapshot.count -ne $ExpectedCount -or @($snapshot.recipes).Count -ne $ExpectedCount) {
        throw "Snapshot $Path contains $(@($snapshot.recipes).Count) recipes, expected $ExpectedCount"
    }
    return $snapshot
}

$construction = Assert-Snapshot $ConstructionSnapshot $constructionHash 257
$smithing = Assert-Snapshot $SmithingSnapshot $smithingHash 58
if (-not (Test-Path -LiteralPath $RuntimeReport -PathType Leaf)) {
    throw "Missing runtime report $RuntimeReport. Run runRecipeAudit first."
}

function New-Recipe([string]$Id, [string]$Kind) {
    return [pscustomobject]@{
        Id = $Id; Kind = $Kind; TierLower = 0; TierUpper = -1; Overlay = '-'
        Tier = 0; Shapeless = $false; Class = '-'
        Inputs = [System.Collections.Generic.List[object]]::new()
        Outputs = [System.Collections.Generic.List[object]]::new()
    }
}

$currentConstruction = @{}
$currentSmithing = @{}
$runtimeErrors = [System.Collections.Generic.List[string]]::new()
foreach ($line in Get-Content -LiteralPath $RuntimeReport) {
    $p = $line.Split("`t")
    if ($p.Count -eq 0) { continue }
    switch ($p[0]) {
        'ANVIL_CONSTRUCTION' {
            $r = New-Recipe $p[1] 'construction'
            $r.TierLower = [int]$p[2]; $r.TierUpper = [int]$p[3]; $r.Overlay = $p[4]
            $currentConstruction[$r.Id] = $r
        }
        'ANVIL_SMITHING' {
            $r = New-Recipe $p[1] 'smithing'
            $r.Tier = [int]$p[2]; $r.Shapeless = [bool]::Parse($p[3])
            if ($p.Count -ge 5) { $r.Class = $p[4] }
            $currentSmithing[$r.Id] = $r
        }
        'ANVIL_INPUT' {
            $map = if ($p[1].StartsWith('construction:')) { $currentConstruction } else { $currentSmithing }
            if ($map.ContainsKey($p[1])) {
                $map[$p[1]].Inputs.Add([pscustomobject]@{
                    Index = [int]$p[2]; Id = $p[3]; Count = [int]$p[4]; Variant = $p[5]; Fluid = $false
                })
            }
        }
        'ANVIL_FLUID_INPUT' {
            if ($currentConstruction.ContainsKey($p[1])) {
                $currentConstruction[$p[1]].Inputs.Add([pscustomobject]@{
                    Index = [int]$p[2]; Id = 'fluid:' + $p[3]; Count = [int]$p[4]; Variant = '-'; Fluid = $true
                })
            }
        }
        'ANVIL_OUTPUT' {
            $map = if ($p[1].StartsWith('construction:')) { $currentConstruction } else { $currentSmithing }
            if ($map.ContainsKey($p[1])) {
                $map[$p[1]].Outputs.Add([pscustomobject]@{
                    Id = $p[2]; Count = [int]$p[3]; Variant = $p[4]; Chance = [double]::Parse($p[5], [Globalization.CultureInfo]::InvariantCulture)
                })
            }
        }
        'ANVIL_ERROR' { $runtimeErrors.Add($line) }
    }
}
if ($runtimeErrors.Count -gt 0) { throw "Runtime anvil audit contains $($runtimeErrors.Count) error line(s)" }
if ($currentConstruction.Count -ne 275 -or $currentSmithing.Count -ne 59) {
    throw "Runtime anvil table changed unexpectedly: construction=$($currentConstruction.Count), smithing=$($currentSmithing.Count)"
}

$oreRoutes = @{
    anyConcrete='reinhardtshbm:concrete'; billetPlutonium239='reinhardtshbm:billet_pu239'
    billetUranium='reinhardtshbm:billet_uranium'; billetUranium238='reinhardtshbm:billet_u238'
    billetZirconium='reinhardtshbm:billet_zirconium'; boltSteel='reinhardtshbm:bolt_steel'
    boltTungsten='reinhardtshbm:bolt_tungsten'; cobblestone='minecraft:cobblestone'
    dustAnyPlastic='reinhardtshbm:powder_polymer'; dustCoal='reinhardtshbm:powder_coal'
    dustDiamond='reinhardtshbm:powder_diamond'; dustEmerald='reinhardtshbm:powder_emerald'
    dustLapis='reinhardtshbm:powder_lapis'; dustNetherQuartz='reinhardtshbm:powder_quartz'
    dustNiobium='reinhardtshbm:powder_niobium'; ingotAluminum='reinhardtshbm:ingot_aluminium'
    ingotAnyHardPlastic='reinhardtshbm:ingot_pc'; ingotAnyPlastic='reinhardtshbm:ingot_polymer'
    ingotArsenicBronze='reinhardtshbm:ingot_arsenic_bronze'; ingotBeryllium='reinhardtshbm:ingot_beryllium'
    ingotBismuthBronze='reinhardtshbm:ingot_bismuth_bronze'; ingotBrick='minecraft:brick'
    ingotCarbon='reinhardtshbm:ingot_graphite'; ingotCMBSteel='reinhardtshbm:ingot_combine_steel'
    ingotCopper='minecraft:copper_ingot'; ingotDineutronium='reinhardtshbm:ingot_dineutronium'
    ingotDuraSteel='reinhardtshbm:ingot_dura_steel'; ingotGold='minecraft:gold_ingot'
    ingotGunMetal='reinhardtshbm:ingot_gunmetal'; ingotIron='minecraft:iron_ingot'
    ingotLead='reinhardtshbm:ingot_lead'; ingotMagnetizedTungsten='reinhardtshbm:ingot_magnetized_tungsten'
    ingotMingrade='reinhardtshbm:ingot_red_copper'; ingotNiobium='reinhardtshbm:ingot_niobium'
    ingotOsmiridium='reinhardtshbm:ingot_osmiridium'; ingotRubber='reinhardtshbm:ingot_rubber'
    ingotSaturnite='reinhardtshbm:ingot_saturnite'; ingotSchrabidate='reinhardtshbm:ingot_schrabidate'
    ingotSchrabidium='reinhardtshbm:ingot_schrabidium'; ingotStarmetal='reinhardtshbm:ingot_starmetal'
    ingotSteel='reinhardtshbm:ingot_steel'; ingotTitanium='reinhardtshbm:ingot_titanium'
    ingotTungsten='reinhardtshbm:ingot_tungsten'; ingotWeaponSteel='reinhardtshbm:ingot_weaponsteel'
    ingotWorkersAlloy='reinhardtshbm:ingot_desh'; ingotZirconium='reinhardtshbm:ingot_zirconium'
    logWood='minecraft:oak_log'; ntmpipeCopper='reinhardtshbm:pipe_copper'
    ntmpipeLead='reinhardtshbm:pipe_lead'; ntmpipeSteel='reinhardtshbm:pipe_steel'
    plankWood='minecraft:oak_planks'; plateAluminum='reinhardtshbm:plate_aluminium'
    plateCopper='reinhardtshbm:plate_copper'; plateDuraSteel='reinhardtshbm:plate_dura_steel'
    plateIron='reinhardtshbm:plate_iron'; plateLead='reinhardtshbm:plate_lead'
    plateSaturnite='reinhardtshbm:plate_saturnite'; plateSextupleAluminum='reinhardtshbm:plate_welded_aluminium'
    plateSteel='reinhardtshbm:plate_steel'; plateTitanium='reinhardtshbm:plate_titanium'
    plateTripleCopper='reinhardtshbm:plate_cast_copper'; plateTripleIron='reinhardtshbm:plate_cast_iron'
    plateTripleSteel='reinhardtshbm:plate_cast_steel'; plateWeaponSteel='reinhardtshbm:plate_weaponsteel'
    shellSteel='reinhardtshbm:shell_steel'; stone='minecraft:stone'
    wireDenseGold='reinhardtshbm:wire_dense_gold'; wireDenseMingrade='reinhardtshbm:wire_dense_red_copper'
    wireFineCopper='reinhardtshbm:wire_copper'; wireFineMagnetizedTungsten='reinhardtshbm:wire_magnetized_tungsten'
    wireFineTungsten='reinhardtshbm:wire_tungsten'; blockIron='minecraft:iron_block'
    nuggetGold='minecraft:gold_nugget'
}

$wireDamage = @{699='carbon';7900='gold';12626='schrabidium';2900='copper';7400='tungsten';1300='aluminium';8200='lead';4000='zirconium';30='steel';31='red_copper';38='magnetized_tungsten'}
$shellDamage = @{30='steel';34='saturnite';50='weaponsteel';1300='aluminium';2200='titanium';2900='copper'}
$pipeDamage = @{30='steel';33='dura_steel';1300='aluminium';2600='iron';2900='copper';8200='lead';20003='rubber'}
$pileDamage = @{0='ra226be';1='po210be';2='zr';3='nu'}
$circuitDamage = @{0='vacuum_tube';1='capacitor';3='pcb';7='analog';8='basic';9='advanced'}
$moldDamage = @{0='nugget';1='billet';2='ingot';3='plate';19='plate_cast';13='plates_cast';4='wire';5='blade';6='blades';7='stamp';8='shell';9='pipe';10='ingots';11='plates';12='block';20='wire_dense';21='wires_dense';26='mechanism'}

function Resolve-Stack([string]$OldId, [int]$Damage) {
    $variant = '-'
    if ($OldId.StartsWith('minecraft:')) {
        $id = switch ($OldId) {
            'minecraft:brick_block' { 'minecraft:bricks' }
            'minecraft:stonebrick' { 'minecraft:stone_bricks' }
            'minecraft:dye' { if ($Damage -eq 4) { 'minecraft:lapis_lazuli' } else { 'minecraft:white_dye' } }
            default { $OldId }
        }
        return [pscustomobject]@{ Id=$id; Variant=$variant }
    }
    if (-not $OldId.StartsWith('hbm:')) { return [pscustomobject]@{ Id=$OldId; Variant=$variant } }
    $base = $OldId.Substring(4) -replace '^(item\.|tile\.)',''
    switch ($base) {
        'ingot_copper' { return [pscustomobject]@{Id='minecraft:copper_ingot';Variant='-'} }
        'arc_electrode' { return [pscustomobject]@{Id='reinhardtshbm:arc_electrode_graphite';Variant='-'} }
        'chunk_ore' { return [pscustomobject]@{Id='reinhardtshbm:chunk_ore_rare';Variant='-'} }
        'wire_fine' { return [pscustomobject]@{Id=('reinhardtshbm:wire_' + $wireDamage[$Damage]);Variant='-'} }
        'shell' { return [pscustomobject]@{Id=('reinhardtshbm:shell_' + $shellDamage[$Damage]);Variant='-'} }
        'pipe' { return [pscustomobject]@{Id=('reinhardtshbm:pipe_' + $pipeDamage[$Damage]);Variant='-'} }
        'pile_rod' { return [pscustomobject]@{Id=('reinhardtshbm:pile_rod_' + $pileDamage[$Damage]);Variant='-'} }
        'circuit' { return [pscustomobject]@{Id=('reinhardtshbm:circuit_' + $circuitDamage[$Damage]);Variant='-'} }
        'gear_large' {
            return [pscustomobject]@{Id=$(if($Damage -eq 1){'reinhardtshbm:gear_large_steel'}else{'reinhardtshbm:gear_large'});Variant='-'}
        }
        'plate_welded' { return [pscustomobject]@{Id='reinhardtshbm:plate_welded_tcalloy';Variant='-'} }
        'battery_sc' { return [pscustomobject]@{Id='reinhardtshbm:battery_sc';Variant=$(if($Damage -eq 2){'ra226'}else{'-'})} }
        'siren_track' { return [pscustomobject]@{Id='reinhardtshbm:siren_track';Variant=('track:' + $Damage)} }
        'red_cable_box' { return [pscustomobject]@{Id='reinhardtshbm:red_cable_box';Variant=('size:' + $Damage)} }
        'deco_toaster' { return [pscustomobject]@{Id='reinhardtshbm:deco_toaster';Variant=('variant:' + $Damage)} }
        'filing_cabinet' { return [pscustomobject]@{Id='reinhardtshbm:filing_cabinet';Variant=('variant:' + $Damage)} }
        'ingot_steel_dusted' { return [pscustomobject]@{Id='reinhardtshbm:ingot_steel_dusted';Variant=('grade:' + $Damage)} }
        'fluid_duct_box' {
            $variants = @(
                'fluid_duct_box', 'fluid_duct_box_copper', 'fluid_duct_box_white',
                'fluid_duct_box_silver_size_1', 'fluid_duct_box_copper_size_1', 'fluid_duct_box_white_size_1',
                'fluid_duct_box_silver_size_2', 'fluid_duct_box_copper_size_2', 'fluid_duct_box_white_size_2',
                'fluid_duct_box_silver_size_3', 'fluid_duct_box_copper_size_3', 'fluid_duct_box_white_size_3',
                'fluid_duct_box_silver_size_4', 'fluid_duct_box_copper_size_4', 'fluid_duct_box_white_size_4'
            )
            if ($Damage -lt 0 -or $Damage -ge $variants.Count) { throw "Invalid legacy fluid_duct_box metadata $Damage" }
            return [pscustomobject]@{Id=('reinhardtshbm:' + $variants[$Damage]);Variant='-'}
        }
        'fluid_duct_exhaust' {
            if (($Damage % 3) -ne 0 -or $Damage -lt 0 -or $Damage -gt 12) {
                throw "Invalid legacy fluid_duct_exhaust metadata $Damage"
            }
            $size = [int]($Damage / 3)
            $id = if ($size -eq 0) { 'fluid_duct_exhaust' } else { "fluid_duct_exhaust_size_$size" }
            return [pscustomobject]@{Id=('reinhardtshbm:' + $id);Variant='-'}
        }
        'mold' {
            $name = $moldDamage[$Damage]
            return [pscustomobject]@{Id=$(if($name){'reinhardtshbm:mold_' + $name}else{'reinhardtshbm:retired_mold_' + $Damage});Variant='-'}
        }
        default { return [pscustomobject]@{Id=('reinhardtshbm:' + $base);Variant=$(if($Damage -eq 32767){'*'}else{'-'})} }
    }
}

function Resolve-Ore([string]$Name, [int]$Count) {
    if ($Name -eq 'container1000sourgas') {
        return [pscustomobject]@{Id='fluid:sourgas';Count=($Count * 1000);Variant='-';Fluid=$true}
    }
    if (-not $oreRoutes.ContainsKey($Name)) { throw "No reviewed modern representative for ore dictionary route '$Name'" }
    return [pscustomobject]@{Id=$oreRoutes[$Name];Count=$Count;Variant='-';Fluid=$false}
}

function Resolve-ConstructionInput([object[]]$Tuple) {
    $count = if ($Tuple.Count -ge 3) { [int]$Tuple[2] } else { 1 }
    if ($Tuple[0] -eq 'dict') { return Resolve-Ore ([string]$Tuple[1]) $count }
    if ($Tuple[0] -ne 'item') { throw "Unknown legacy anvil input kind '$($Tuple[0])'" }
    $damage = if ($Tuple.Count -ge 4) { [int]$Tuple[3] } else { 0 }
    $stack = Resolve-Stack ([string]$Tuple[1]) $damage
    return [pscustomobject]@{Id=$stack.Id;Count=$count;Variant=$stack.Variant;Fluid=$false}
}

function Resolve-ConstructionOutput([object[]]$Output) {
    if ($Output.Count -eq 2) { $count=1; $damage=0; $chance=[double]$Output[1] }
    elseif ($Output.Count -eq 3) { $count=[int]$Output[1]; $damage=0; $chance=[double]$Output[2] }
    elseif ($Output.Count -eq 4) { $count=[int]$Output[1]; $damage=[int]$Output[2]; $chance=[double]$Output[3] }
    else { throw "Unsupported legacy output tuple length $($Output.Count)" }
    $stack = Resolve-Stack ([string]$Output[0]) $damage
    return [pscustomobject]@{Id=$stack.Id;Count=$count;Variant=$stack.Variant;Chance=$chance}
}

function Output-Key([object]$Output) {
    $chance = ([double]$Output.Chance).ToString('R', [Globalization.CultureInfo]::InvariantCulture)
    return "$($Output.Id)|$($Output.Count)|$($Output.Variant)|$chance"
}

function Test-Outputs([object[]]$Expected, [object]$Current) {
    $a = @($Expected | ForEach-Object { Output-Key $_ } | Sort-Object)
    $b = @($Current.Outputs | ForEach-Object { Output-Key $_ } | Sort-Object)
    return ($a.Count -eq $b.Count -and (@(Compare-Object $a $b -CaseSensitive).Count -eq 0))
}

function Test-InputRoute([object]$Expected, [object[]]$Candidates) {
    return @($Candidates | Where-Object {
        $_.Id -ceq $Expected.Id -and $_.Count -eq $Expected.Count -and
        ($Expected.Variant -eq '*' -or $_.Variant -ceq $Expected.Variant)
    }).Count -gt 0
}

function Test-ConstructionRecipe([object]$Legacy, [object]$Current) {
    if ($Current.TierLower -ne [int]$Legacy.tierLower -or $Current.TierUpper -ne [int]$Legacy.tierUpper -or
        $Current.Overlay -cne [string]$Legacy.overlay) { return $false }
    $expectedOutputs = foreach ($o in $Legacy.outputs) { Resolve-ConstructionOutput @($o) }
    if (-not (Test-Outputs @($expectedOutputs) $Current)) { return $false }
    $expectedInputs = for ($i=0; $i-lt @($Legacy.inputs).Count; $i++) {
        [pscustomobject]@{Index=$i;Route=(Resolve-ConstructionInput @($Legacy.inputs[$i]))}
    }
    $indices = @($Current.Inputs | Select-Object -ExpandProperty Index -Unique)
    if ($indices.Count -ne @($Legacy.inputs).Count) { return $false }
    foreach ($expected in $expectedInputs) {
        if (-not (Test-InputRoute $expected.Route @($Current.Inputs | Where-Object Index -eq $expected.Index))) { return $false }
    }
    return $true
}

function Expected-SmithingClass([string]$OldClass) {
    switch -Wildcard ($OldClass) {
        '*AnvilSmithingHotRecipe' { 'AnvilSmithingHotRecipe' }
        '*AnvilSmithingMold' { 'AnvilMoldSmithingRecipe' }
        '*AnvilSmithingCyanideRecipe' { 'AnvilPoisoningRecipe' }
        '*AnvilSmithingRenameRecipe' { 'AnvilRenamingRecipe' }
        default { 'AnvilSmithingRecipe' }
    }
}

function Resolve-SmithingStack([object]$Stack, [string]$RecipeClass, [bool]$Output) {
    if ($null -ne $Stack.oreName) { return Resolve-Ore ([string]$Stack.oreName) ([int]$Stack.count) }
    $resolved = Resolve-Stack ([string]$Stack.id) ([int]$Stack.damage)
    $variant = $resolved.Variant
    if ($Output -and $RecipeClass -like '*AnvilSmithingHotRecipe' -and $resolved.Id -in @(
        'reinhardtshbm:ingot_chainsteel',
        'reinhardtshbm:ingot_meteorite_forged',
        'reinhardtshbm:blade_meteorite'
    )) {
        $variant = 'hot'
    }
    if ($Output -and $RecipeClass -like '*AnvilSmithingCyanideRecipe') {
        $variant = 'custom_data:{ntmCyanide:1b}'
    }
    return [pscustomobject]@{Id=$resolved.Id;Count=[int]$Stack.count;Variant=$variant;Fluid=$false}
}

function Test-SmithingRecipe([object]$Legacy, [object]$Current) {
    if ($Current.Tier -ne [int]$Legacy.tier -or $Current.Shapeless -ne [bool]$Legacy.shapeless -or
        $Current.Class -cne (Expected-SmithingClass ([string]$Legacy.class))) { return $false }
    $out = Resolve-SmithingStack $Legacy.output ([string]$Legacy.class) $true
    $expectedOutput = [pscustomobject]@{Id=$out.Id;Count=$out.Count;Variant=$out.Variant;Chance=1.0}
    if (-not (Test-Outputs @($expectedOutput) $Current)) { return $false }

    $leftRoutes = [System.Collections.Generic.List[object]]::new()
    if ($null -ne $Legacy.moldMatch -and $null -ne $Legacy.moldMatch.stacks) {
        foreach ($stack in $Legacy.moldMatch.stacks) { $leftRoutes.Add((Resolve-SmithingStack $stack ([string]$Legacy.class) $false)) }
    } else {
        $leftRoutes.Add((Resolve-SmithingStack $Legacy.left ([string]$Legacy.class) $false))
    }
    foreach ($route in $leftRoutes) {
        if (-not (Test-InputRoute $route @($Current.Inputs | Where-Object Index -eq 0))) { return $false }
    }
    $right = Resolve-SmithingStack $Legacy.right ([string]$Legacy.class) $false
    if ([string]$Legacy.class -like '*AnvilSmithingRenameRecipe' -and $right.Count -eq 0) {
        # The legacy dynamic rename recipe serialized its representative name
        # tag with count zero; the actual operation consumes one name tag.
        $right.Count = 1
    }
    if (-not (Test-InputRoute $right @($Current.Inputs | Where-Object Index -eq 1))) { return $false }
    return @($Current.Inputs | Select-Object -ExpandProperty Index -Unique).Count -eq 2
}

$constructionRows = [System.Collections.Generic.List[object]]::new()
$usedConstruction = [System.Collections.Generic.HashSet[string]]::new()
for ($index=0; $index -lt @($construction.recipes).Count; $index++) {
    $legacy = $construction.recipes[$index]
    $disposition = ''
    $currentId = '-'
    if ($index -eq 38) { $disposition = 'RETIRED_DEPTH_SYSTEM' }
    elseif ($index -in @(174,175,176,177,178,179,181,182)) { $disposition = 'RETIRED_GUN_SYSTEM' }
    elseif ($index -in @(217,221)) { $disposition = 'OBSOLETE_ACTIVE_BLOCK_STATE' }
    else {
        $matches = @($currentConstruction.Values | Where-Object { Test-ConstructionRecipe $legacy $_ } | Sort-Object Id)
        $unused = @($matches | Where-Object { -not $usedConstruction.Contains($_.Id) })
        if ($unused.Count -gt 0) {
            $currentId = $unused[0].Id; [void]$usedConstruction.Add($currentId); $disposition = 'EXACT'
        } elseif ($matches.Count -gt 0) {
            $currentId = $matches[0].Id; $disposition = 'COALESCED_IDENTICAL'
        } elseif ($index -ge 102 -and $index -le 141) {
            $disposition = 'UNRESOLVED_DUCT_VARIANT_GAP'
        } else { $disposition = 'MISSING_OR_CHANGED' }
    }
    $constructionRows.Add([pscustomobject]@{Index=$index;Disposition=$disposition;Current=$currentId;Legacy=($legacy|ConvertTo-Json -Depth 12 -Compress)})
}

$smithingRows = [System.Collections.Generic.List[object]]::new()
$usedSmithing = [System.Collections.Generic.HashSet[string]]::new()
foreach ($legacy in $smithing.recipes) {
    $matches = @($currentSmithing.Values | Where-Object { Test-SmithingRecipe $legacy $_ } | Sort-Object Id)
    $unused = @($matches | Where-Object { -not $usedSmithing.Contains($_.Id) })
    if ($unused.Count -gt 0) {
        $id=$unused[0].Id; [void]$usedSmithing.Add($id); $disposition='EXACT'
    } elseif ($matches.Count -gt 0) {
        $id=$matches[0].Id; $disposition='COALESCED_IDENTICAL'
    } else { $id='-'; $disposition='MISSING_OR_CHANGED' }
    $smithingRows.Add([pscustomobject]@{Index=[int]$legacy.index;Disposition=$disposition;Current=$id;Legacy=($legacy|ConvertTo-Json -Depth 12 -Compress)})
}

$constructionProblems = @($constructionRows | Where-Object Disposition -in @('UNRESOLVED_DUCT_VARIANT_GAP','MISSING_OR_CHANGED'))
$smithingProblems = @($smithingRows | Where-Object Disposition -eq 'MISSING_OR_CHANGED')
$modernConstruction = @($currentConstruction.Values | Where-Object { -not $usedConstruction.Contains($_.Id) } | Sort-Object Id)
$modernSmithing = @($currentSmithing.Values | Where-Object { -not $usedSmithing.Contains($_.Id) } | Sort-Object Id)

$lines = [System.Collections.Generic.List[string]]::new()
$lines.Add('Latest-upstream exact anvil recipe audit')
$lines.Add("Reference commit: $referenceCommit")
$lines.Add("Legacy construction registrations: $(@($construction.recipes).Count)")
$lines.Add("Current construction registrations: $($currentConstruction.Count)")
$lines.Add("Legacy two-slot smithing registrations: $(@($smithing.recipes).Count)")
$lines.Add("Current two-slot smithing registrations: $($currentSmithing.Count)")
$lines.Add('')
$lines.Add('Construction classifications:')
foreach ($g in @($constructionRows | Group-Object Disposition | Sort-Object Name)) { $lines.Add("  $($g.Name): $($g.Count)") }
$lines.Add('Smithing classifications:')
foreach ($g in @($smithingRows | Group-Object Disposition | Sort-Object Name)) { $lines.Add("  $($g.Name): $($g.Count)") }
$lines.Add('')
$lines.Add("Unresolved construction mismatches: $($constructionProblems.Count)")
foreach ($r in $constructionProblems) { $lines.Add("  legacy#$($r.Index) [$($r.Disposition)] $($r.Legacy)") }
$lines.Add("Unresolved smithing mismatches: $($smithingProblems.Count)")
foreach ($r in $smithingProblems) { $lines.Add("  legacy#$($r.Index) [$($r.Disposition)] $($r.Legacy)") }
$lines.Add('')
$lines.Add("Current construction recipes not consumed by a legacy exact match: $($modernConstruction.Count)")
foreach ($r in $modernConstruction) { $lines.Add("  $($r.Id): outputs=" + (($r.Outputs | ForEach-Object { Output-Key $_ }) -join ';')) }
$lines.Add("Current smithing recipes not consumed by a legacy exact match: $($modernSmithing.Count)")
foreach ($r in $modernSmithing) { $lines.Add("  $($r.Id): class=$($r.Class) outputs=" + (($r.Outputs | ForEach-Object { Output-Key $_ }) -join ';')) }

$parent = Split-Path -Parent $OutputReport
if ($parent) { New-Item -ItemType Directory -Path $parent -Force | Out-Null }
[IO.File]::WriteAllLines((Join-Path (Get-Location) $OutputReport), $lines, [Text.UTF8Encoding]::new($false))

$problemCount = $constructionProblems.Count + $smithingProblems.Count
Write-Host "Anvil recipe audit: 257 construction + 58 smithing legacy registrations, $problemCount unresolved mismatch(es)."
Write-Host "Report: $OutputReport"
if ($FailOnMismatch -and $problemCount -gt 0) { exit 1 }
