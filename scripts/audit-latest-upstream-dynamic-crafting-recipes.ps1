param(
    [string]$LegacySnapshot = "gradle/verification/latest-upstream-crafting-recipes.json",
    [string]$RuntimeReport = "run-recipe-audit/recipe-audit.tsv",
    [string]$OutputReport = "build/reports/latest-upstream-dynamic-crafting-recipes.txt",
    [switch]$FailOnMismatch
)

$ErrorActionPreference = "Stop"
$referenceCommit = "608fec4a83a1846864f0d7871f26408aabd3b5fc"
$snapshotHash = "7B18818FAC18EF83E5CDE0A8408FD9BE5E759878CF7B59BFAB92BD95B7A23E86"

if (-not (Test-Path -LiteralPath $LegacySnapshot -PathType Leaf)) {
    throw "Missing exact legacy crafting snapshot: $LegacySnapshot"
}
if ((Get-FileHash -LiteralPath $LegacySnapshot -Algorithm SHA256).Hash -cne $snapshotHash) {
    throw "Legacy crafting snapshot hash does not match the pinned latest-upstream export"
}
if (-not (Test-Path -LiteralPath $RuntimeReport -PathType Leaf)) {
    throw "Missing runtime recipe report: $RuntimeReport. Run runRecipeAudit first."
}

$snapshot = Get-Content -LiteralPath $LegacySnapshot -Raw | ConvertFrom-Json
if ($snapshot.referenceCommit -cne $referenceCommit) {
    throw "Legacy crafting snapshot commit is '$($snapshot.referenceCommit)', expected '$referenceCommit'"
}

$recipeClasses = @{}
$recipeInputs = @{}
$recipeOutputs = @{}
foreach ($line in Get-Content -LiteralPath $RuntimeReport) {
    $parts = $line.Split("`t")
    if ($parts.Count -lt 2) { continue }
    switch ($parts[0]) {
        'RECIPE_CLASS' {
            if ($parts.Count -ge 3) { $recipeClasses[$parts[1]] = $parts[2] }
        }
        'RECIPE_INPUT' {
            if ($parts.Count -ge 5) {
                if (-not $recipeInputs.ContainsKey($parts[1])) {
                    $recipeInputs[$parts[1]] = [System.Collections.Generic.HashSet[string]]::new([System.StringComparer]::Ordinal)
                }
                [void]$recipeInputs[$parts[1]].Add($parts[3])
            }
        }
        'RECIPE_OUTPUT' {
            if ($parts.Count -ge 5) {
                $recipeOutputs[$parts[1]] = "$($parts[2])x$($parts[3])[$($parts[4])]"
            }
        }
    }
}

$problems = [System.Collections.Generic.List[string]]::new()
$groups = [System.Collections.Generic.List[string]]::new()

function Add-Problem([string]$Code, [string]$Evidence) {
    $problems.Add("[$Code] $Evidence")
}

function Require-SourceContract([string]$Path, [string[]]$Patterns, [string]$Code) {
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) {
        Add-Problem $Code "missing source file $Path"
        return $false
    }
    $source = Get-Content -LiteralPath $Path -Raw
    $ok = $true
    foreach ($pattern in $Patterns) {
        if ($source -notmatch $pattern) {
            Add-Problem $Code "source contract '$pattern' is absent from $Path"
            $ok = $false
        }
    }
    return $ok
}

# The old CraftingManager expands four recipes for every non-NONE legacy
# fluid: one/eight new ducts and one/eight already typed ducts.  The modern
# custom recipe covers the same Cartesian set without materialising hundreds
# of JSON recipes.
$legacyPipeRows = @($snapshot.recipes | Where-Object {
    $null -ne $_.output -and $_.output.id -ceq 'hbm:item.fluid_duct'
})
$pipeOk = $true
if ($legacyPipeRows.Count -ne 624) {
    Add-Problem 'FLUID_DUCT_LEGACY_EXPORT' "expected 624 expanded legacy duct recipes, found $($legacyPipeRows.Count)"
    $pipeOk = $false
}
$pipeGroups = @($legacyPipeRows | Group-Object { [int]$_.output.damage } | Sort-Object { [int]$_.Name })
if ($pipeGroups.Count -ne 156 -or [int]$pipeGroups[0].Name -ne 1 -or [int]$pipeGroups[-1].Name -ne 156) {
    Add-Problem 'FLUID_DUCT_LEGACY_EXPORT' "expected fluid metadata IDs 1..156, found $($pipeGroups.Count) unique IDs"
    $pipeOk = $false
}
foreach ($group in $pipeGroups) {
    $counts = @($group.Group | ForEach-Object { [int]$_.output.count } | Sort-Object)
    if ($group.Count -ne 4 -or ($counts -join ',') -cne '1,1,8,8') {
        Add-Problem 'FLUID_DUCT_LEGACY_EXPORT' "fluid metadata $($group.Name) does not contain the exact 1,1,8,8 recipe set"
        $pipeOk = $false
    }
}

$fluidDefinitionPath = 'src/main/java/com/reinhardt/hbm/fluid/HbmFluidDefinitions.java'
$fluidIds = @()
foreach ($line in Get-Content -LiteralPath $fluidDefinitionPath) {
    if ($line -match '^\s*definition\((?<id>\d+),') { $fluidIds += [int]$Matches.id }
}
$missingLegacyFluidIds = @(0..156 | Where-Object { $_ -notin $fluidIds })
if ($missingLegacyFluidIds.Count -gt 0) {
    Add-Problem 'FLUID_DUCT_FLUID_REGISTRY' "modern fluid registry is missing legacy IDs: $($missingLegacyFluidIds -join ',')"
    $pipeOk = $false
}
if ($recipeClasses['reinhardtshbm:fluid_duct_retype'] -cne 'com.reinhardt.hbm.recipe.FluidDuctRetypeRecipe') {
    Add-Problem 'FLUID_DUCT_RUNTIME' "fluid_duct_retype is absent or has runtime class '$($recipeClasses['reinhardtshbm:fluid_duct_retype'])'"
    $pipeOk = $false
}
$pipeSourceOk = Require-SourceContract 'src/main/java/com/reinhardt/hbm/recipe/FluidDuctRetypeRecipe.java' @(
    'identifiers\s*==\s*1\s*&&\s*ducts\s*>\s*0',
    'HbmFluidDuctItem\.forFluid\(state\.fluid\(\),\s*state\.ducts\(\)\)',
    'remaining\.set\(slot,\s*copy\)'
) 'FLUID_DUCT_RUNTIME'
$pipeOk = $pipeOk -and $pipeSourceOk
$groups.Add("FLUID_DUCT`tregistrations=624`tstatus=$(if ($pipeOk) {'EXACT_DYNAMIC'} else {'PROBLEM'})`tevidence=all legacy fluid IDs 1..156, one/eight-count routes, retyping and identifier preservation")

# ContainerUpgradeCraftingHandler is shaped crafting plus a behavior contract:
# the source block entity payload must survive the upgrade.  Structural parity
# is checked by the complete crafting audit; here we verify the serializer that
# carries that payload is actually active at runtime.
$containerRows = @($snapshot.recipes | Where-Object {
    $_.class -ceq 'com.hbm.crafting.handlers.ContainerUpgradeCraftingHandler'
})
if ($containerRows.Count -ne 5) {
    Add-Problem 'CONTAINER_UPGRADE_EXPORT' "expected five legacy container-upgrade recipes, found $($containerRows.Count)"
}
$containerRecipes = [ordered]@{
    'reinhardtshbm:crate_desh_upgrade' = 199
    'reinhardtshbm:crate_tungsten_upgrade' = 200
    'reinhardtshbm:safe' = 201
    'reinhardtshbm:mass_storage_desh' = 203
    'reinhardtshbm:mass_storage_resistant' = 204
}
$containerExact = 0
foreach ($entry in $containerRecipes.GetEnumerator()) {
    $actual = $recipeClasses[$entry.Key]
    if ($actual -ceq 'com.reinhardt.hbm.recipe.StorageCrateUpgradeRecipe') {
        $containerExact++
    } else {
        Add-Problem 'CONTAINER_DATA_PRESERVATION' "legacy#$($entry.Value) $($entry.Key) uses '$actual' instead of StorageCrateUpgradeRecipe, so stored contents are not copied"
    }
}
$groups.Add("CONTAINER_UPGRADES`tregistrations=5`tstatus=$(if ($containerExact -eq 5) {'EXACT_DYNAMIC'} else {'PROBLEM'})`texact=$containerExact`tproblems=$(5-$containerExact)")

# Five special IRecipe handlers are each represented by one modern custom
# recipe.  Source-contract checks cover the data-dependent rules that a static
# ingredient dump cannot express.
$specialContracts = @(
    [pscustomobject]@{
        Name='RBMK_FUEL_DISASSEMBLY'; Recipe='reinhardtshbm:rbmk_fuel_disassembly';
        Class='com.reinhardt.hbm.recipe.RbmkFuelDisassemblyRecipe';
        Path='src/main/java/com/reinhardt/hbm/recipe/RbmkFuelDisassemblyRecipe.java';
        Patterns=@('depletion\s*<\s*0\.01D','hullHeat\(stack\)\s*>=\s*50\.0D','coreHeat\(stack\)\s*>=\s*50\.0D','result\.setCount\(8\)','xenon\(stack\)\s*>=\s*0\.5D')
    },
    [pscustomobject]@{
        Name='CARGO_SHELL'; Recipe='reinhardtshbm:ammo_arty_cargo_fill';
        Class='com.reinhardt.hbm.recipe.CargoShellRecipe';
        Path='src/main/java/com/reinhardt/hbm/recipe/CargoShellRecipe.java';
        Patterns=@('itemCount\s*==\s*2\s*&&\s*shellCount\s*==\s*1','AmmoArtyItem\.withCargo','hasCraftingRemainingItem')
    },
    [pscustomobject]@{
        Name='SCRAPS_SPLIT'; Recipe='reinhardtshbm:scraps_split';
        Class='com.reinhardt.hbm.recipe.ScrapsSplitRecipe';
        Path='src/main/java/com/reinhardt/hbm/recipe/ScrapsSplitRecipe.java';
        Patterns=@('contents\.amount\(\)\s*/\s*2','result\.setCount\(2\)','contents\.amount\(\)\s*<\s*2')
    },
    [pscustomobject]@{
        Name='UNIVERSAL_GRENADE'; Recipe='reinhardtshbm:universal_grenade';
        Class='com.reinhardt.hbm.recipe.UniversalGrenadeRecipe';
        Path='src/main/java/com/reinhardt/hbm/recipe/UniversalGrenadeRecipe.java';
        Patterns=@('count\s*<\s*3\s*\|\|\s*count\s*>\s*4','filling\.supports\(shell\)','UniversalGrenadeItem\.make')
    }
)

$specialExact = 0
foreach ($contract in $specialContracts) {
    $ok = $true
    if ($recipeClasses[$contract.Recipe] -cne $contract.Class) {
        Add-Problem "$($contract.Name)_RUNTIME" "$($contract.Recipe) has runtime class '$($recipeClasses[$contract.Recipe])', expected '$($contract.Class)'"
        $ok = $false
    }
    $ok = (Require-SourceContract $contract.Path $contract.Patterns "$($contract.Name)_SOURCE") -and $ok
    if ($ok) { $specialExact++ }
    $groups.Add("$($contract.Name)`tregistrations=1`tstatus=$(if ($ok) {'EXACT_DYNAMIC'} else {'PROBLEM'})")
}

$mkuOk = $true
if ($recipeClasses['reinhardtshbm:mku'] -cne 'com.reinhardt.hbm.recipe.MkuCraftingRecipe') {
    Add-Problem 'MKU_RUNTIME' "mku custom recipe is absent or has runtime class '$($recipeClasses['reinhardtshbm:mku'])'"
    $mkuOk = $false
}
$mkuInputs = if ($recipeInputs.ContainsKey('reinhardtshbm:mku')) { $recipeInputs['reinhardtshbm:mku'] } else { [System.Collections.Generic.HashSet[string]]::new() }
$expectedMkuInputs = @(
    'reinhardtshbm:powder_iodine', 'reinhardtshbm:powder_fire', 'reinhardtshbm:dust',
    'reinhardtshbm:nugget_mercury', 'reinhardtshbm:morning_glory', 'reinhardtshbm:syringe_metal_empty'
)
$missingMkuInputs = @($expectedMkuInputs | Where-Object { -not $mkuInputs.Contains($_) })
$mkuSource = Get-Content -LiteralPath 'src/main/java/com/reinhardt/hbm/recipe/MkuCraftingRecipe.java' -Raw
$mkuUsesInvalidMercuryId = $mkuSource -match '"ingot_mercury"'
if ($missingMkuInputs.Count -gt 0 -or $mkuUsesInvalidMercuryId) {
    Add-Problem 'MKU_INGREDIENT_GAP' "runtime MKU ingredient set is missing $($missingMkuInputs -join ','); MkuCraftingRecipe still looks up nonexistent reinhardtshbm:ingot_mercury, while legacy ModItems.ingot_mercury resolves to flattened item nugget_mercury"
    $mkuOk = $false
}
$groups.Add("MKU`tregistrations=1`tstatus=$(if ($mkuOk) {'EXACT_DYNAMIC'} else {'PROBLEM'})`truntimeInputs=$(@($mkuInputs | Sort-Object) -join ',')")

$legacyDynamicRegistrations = 624 + $containerRows.Count + 5
$exactRegistrations = $(if ($pipeOk) { 624 } else { 0 }) + $containerExact + $specialExact + $(if ($mkuOk) { 1 } else { 0 })

$lines = [System.Collections.Generic.List[string]]::new()
$lines.Add('Latest-upstream dynamic crafting recipe parity audit')
$lines.Add("Reference commit: $referenceCommit")
$lines.Add("Legacy dynamic registrations: $legacyDynamicRegistrations")
$lines.Add("Exact behavior registrations: $exactRegistrations")
$lines.Add("Problems: $($problems.Count)")
$lines.Add('')
$lines.Add('PROBLEMS')
foreach ($problem in $problems) { $lines.Add($problem) }
$lines.Add('')
$lines.Add('GROUPS')
foreach ($group in $groups) { $lines.Add($group) }

$outputFile = [System.IO.Path]::GetFullPath($OutputReport)
[System.IO.Directory]::CreateDirectory([System.IO.Path]::GetDirectoryName($outputFile)) | Out-Null
[System.IO.File]::WriteAllLines($outputFile, $lines, [System.Text.UTF8Encoding]::new($false))
Write-Host "Dynamic crafting audit: $legacyDynamicRegistrations registrations, $($problems.Count) problem(s). Report: $outputFile"

if ($FailOnMismatch -and $problems.Count -gt 0) {
    throw "Dynamic crafting audit failed with $($problems.Count) problem(s); see $outputFile"
}
