param(
    [string]$LegacySnapshot = "gradle/verification/latest-upstream-smelting-recipes.json",
    [string]$RuntimeReport = "run-recipe-audit/recipe-audit.tsv",
    [string]$OutputReport = "build/reports/latest-upstream-smelting-recipes.txt",
    [switch]$FailOnMismatch
)

$ErrorActionPreference = 'Stop'
$referenceCommit = '608fec4a83a1846864f0d7871f26408aabd3b5fc'
$snapshotHash = '138F16D27BDE9D901F7078291312CE681B00F7A1E65ECD94B72F24E8B733A649'

if (-not (Test-Path -LiteralPath $LegacySnapshot -PathType Leaf)) {
    throw "Missing exact legacy smelting snapshot: $LegacySnapshot"
}
$actualHash = (Get-FileHash -LiteralPath $LegacySnapshot -Algorithm SHA256).Hash
if ($actualHash -cne $snapshotHash) {
    throw "Legacy smelting snapshot has SHA256 $actualHash, expected $snapshotHash"
}
$snapshot = Get-Content -LiteralPath $LegacySnapshot -Raw | ConvertFrom-Json
if ($snapshot.referenceCommit -cne $referenceCommit) {
    throw "Legacy smelting snapshot commit is '$($snapshot.referenceCommit)', expected '$referenceCommit'"
}
$legacyRecipes = @($snapshot.recipes)
if ([int]$snapshot.count -ne 156 -or $legacyRecipes.Count -ne 156) {
    throw "Legacy smelting snapshot contains $($legacyRecipes.Count) recipes, expected exactly 156"
}
if (-not (Test-Path -LiteralPath $RuntimeReport -PathType Leaf)) {
    throw "Missing runtime recipe report: $RuntimeReport. Run runRecipeAudit first."
}

function New-CookingRecipe([string]$Id, [string]$Type, [bool]$External) {
    return [pscustomobject]@{
        Id = $Id
        Type = $Type
        External = $External
        Experience = [double]::NaN
        CookingTime = -1
        OutputId = '-'
        OutputCount = 0
        OutputVariant = '-'
        OutputHeat = 0
        Inputs = [System.Collections.Generic.List[object]]::new()
    }
}

$currentItems = [System.Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
$current = @{}
$recipeTypes = @{}
$dustedSteelGrades = @{}
foreach ($line in Get-Content -LiteralPath $RuntimeReport) {
    $p = $line.Split("`t")
    if ($p.Count -eq 0) { continue }
    switch ($p[0]) {
        'ITEM' { if ($p.Count -ge 2) { [void]$currentItems.Add($p[1]) } }
        'RECIPE' {
            if ($p.Count -ge 3) {
                $recipeTypes[$p[1]] = $p[2]
                if ($p[2] -ceq 'minecraft:smelting') {
                    $current[$p[1]] = New-CookingRecipe $p[1] $p[2] $false
                }
            }
        }
        'COOKING_DETAILS' {
            if ($current.ContainsKey($p[1])) {
                $current[$p[1]].Experience = [double]::Parse($p[2], [Globalization.CultureInfo]::InvariantCulture)
                $current[$p[1]].CookingTime = [int]$p[3]
            }
        }
        'RECIPE_OUTPUT' {
            if ($current.ContainsKey($p[1])) {
                $current[$p[1]].OutputId = $p[2]
                $current[$p[1]].OutputCount = [int]$p[3]
                $current[$p[1]].OutputVariant = $p[4]
            }
        }
        'RECIPE_OUTPUT_HEAT' {
            if ($current.ContainsKey($p[1])) { $current[$p[1]].OutputHeat = [int]$p[2] }
        }
        'RECIPE_INPUT' {
            if ($current.ContainsKey($p[1])) {
                $current[$p[1]].Inputs.Add([pscustomobject]@{Id=$p[3];Variant=$p[4]})
            }
        }
        'EXTERNAL_COOKING' {
            if ($p.Count -ge 6 -and $p[2] -ceq 'minecraft:smelting') {
                $recipe = New-CookingRecipe $p[1] $p[2] $true
                $recipe.Experience = [double]::Parse($p[3], [Globalization.CultureInfo]::InvariantCulture)
                $recipe.CookingTime = [int]$p[4]
                $current[$p[1]] = $recipe
            } elseif ($p.Count -ge 5 -and $p[2] -ceq 'minecraft:smelting') {
                $recipe = New-CookingRecipe $p[1] $p[2] $true
                $recipe.Experience = [double]::Parse($p[3], [Globalization.CultureInfo]::InvariantCulture)
                $recipe.CookingTime = [int]$p[4]
                $current[$p[1]] = $recipe
            }
        }
        'EXTERNAL_COOKING_OUTPUT' {
            if ($current.ContainsKey($p[1])) {
                $current[$p[1]].OutputId = $p[2]
                $current[$p[1]].OutputCount = [int]$p[3]
                $current[$p[1]].OutputVariant = $p[4]
            }
        }
        'EXTERNAL_COOKING_INPUT' {
            if ($current.ContainsKey($p[1])) {
                $current[$p[1]].Inputs.Add([pscustomobject]@{Id=$p[3];Variant=$p[4]})
            }
        }
        'DUSTED_STEEL_SMELTING' {
            if ($p.Count -ge 4) {
                $dustedSteelGrades[[int]$p[1]] = [pscustomobject]@{
                    OutputGrade = [int]$p[2]
                    OutputHeat = [int]$p[3]
                }
            }
        }
    }
}

if ($current.Count -lt 137) {
    throw "Runtime report contains only $($current.Count) smelting recipes; expected at least the 137 HBM recipes"
}
foreach ($recipe in $current.Values) {
    if ([double]::IsNaN($recipe.Experience) -or $recipe.CookingTime -lt 0 -or $recipe.OutputId -eq '-') {
        throw "Incomplete cooking diagnostics for $($recipe.Id). Re-run runRecipeAudit with the current RecipeDiagnostics."
    }
}

function Get-Base([object]$Stack) {
    if (-not ([string]$Stack.id).StartsWith('hbm:')) { return [string]$Stack.id }
    return ([string]$Stack.id).Substring(4) -replace '^(item\.|tile\.)',''
}

function Get-Suffix([object]$Stack, [string]$Base) {
    $name = ([string]$Stack.unlocalizedName) -replace '^(item\.|tile\.)',''
    if ($name.StartsWith($Base + '.')) { return $name.Substring($Base.Length + 1) }
    return ''
}

function Resolve-Stack([object]$Stack, [bool]$InputStack) {
    $oldId = [string]$Stack.id
    $damage = [int]$Stack.damage
    if ($oldId.StartsWith('minecraft:')) {
        if ($oldId -ceq 'minecraft:coal' -and $damage -eq 1) {
            return @([pscustomobject]@{Id='minecraft:charcoal';Variant='-'})
        }
        return @([pscustomobject]@{Id=$oldId;Variant=$(if($damage -eq 32767){'*'}else{'-'})})
    }
    if (-not $oldId.StartsWith('hbm:')) {
        return @([pscustomobject]@{Id=$oldId;Variant='-'})
    }

    $base = Get-Base $Stack
    $suffix = Get-Suffix $Stack $base
    switch ($base) {
        'arc_electrode_burnt' {
            return @([pscustomobject]@{Id=('reinhardtshbm:arc_electrode_burnt_' + $suffix);Variant='-'})
        }
        'briquette' {
            return @([pscustomobject]@{Id=('reinhardtshbm:briquette_' + $suffix);Variant='-'})
        }
        'coke' {
            return @([pscustomobject]@{Id=('reinhardtshbm:coke_' + $suffix);Variant='-'})
        }
        'crystal_cinnebar' {
            return @([pscustomobject]@{Id='reinhardtshbm:crystal_cinnabar';Variant='-'})
        }
        'cinnebar' {
            return @([pscustomobject]@{Id='reinhardtshbm:cinnabar';Variant='-'})
        }
        'ingot_copper' {
            return @([pscustomobject]@{Id='minecraft:copper_ingot';Variant='-'})
        }
        'ore_copper' {
            return @([pscustomobject]@{Id='minecraft:copper_ore';Variant='-'})
        }
        'chunk_ore' {
            $name = switch ($damage) { 0 {'rare'} 2 {'cryolite'} default { throw "Unhandled legacy chunk_ore metadata $damage" } }
            return @([pscustomobject]@{Id=('reinhardtshbm:chunk_ore_' + $name);Variant='-'})
        }
        'ore_meteor' {
            return @([pscustomobject]@{Id='reinhardtshbm:ore_meteor';Variant=$suffix})
        }
        'plant_flower' {
            if ($damage -ne 1) { throw "Unhandled smelting plant_flower metadata $damage" }
            return @([pscustomobject]@{Id='reinhardtshbm:plant_tobacco';Variant='-'})
        }
        'plant_item' {
            if ($damage -ne 0) { throw "Unhandled smelting plant_item metadata $damage" }
            return @([pscustomobject]@{Id='reinhardtshbm:plant_item_tobacco';Variant='-'})
        }
        'sand_mix' {
            $name = @('boron','lead','uranium','polonium')[$damage]
            return @([pscustomobject]@{Id=('reinhardtshbm:sand_' + $name);Variant='-'})
        }
        'ingot_steel_dusted' {
            return @([pscustomobject]@{Id='reinhardtshbm:ingot_steel_dusted';Variant=('grade:' + $damage)})
        }
        'scrap_plastic' {
            if (-not $InputStack) { return @([pscustomobject]@{Id='reinhardtshbm:scrap_plastic';Variant='-'}) }
            return @($currentItems | Where-Object { $_.StartsWith('reinhardtshbm:scrap_plastic_', [StringComparison]::Ordinal) } |
                Sort-Object | ForEach-Object { [pscustomobject]@{Id=$_;Variant='-'} })
        }
        default {
            return @([pscustomobject]@{
                Id=('reinhardtshbm:' + $base)
                Variant=$(if($InputStack -and $damage -eq 32767){'*'}else{'-'})
            })
        }
    }
}

function Test-Route([object]$Expected, [object]$Actual) {
    return $Expected.Id -ceq $Actual.Id -and
        ($Expected.Variant -eq '*' -or
         ($Expected.Variant -eq '-' -and $Actual.Variant -eq '*') -or
         $Expected.Variant -ceq $Actual.Variant)
}

function Get-InputCandidates([object]$Expected) {
    return @($current.Values | Where-Object {
        @($_.Inputs | Where-Object { Test-Route $Expected $_ }).Count -gt 0
    })
}

function Test-Close([double]$A, [double]$B) {
    return [Math]::Abs($A - $B) -le 0.000001D
}

$rows = [System.Collections.Generic.List[object]]::new()
$seenBehaviors = @{}
$usedCurrent = [System.Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
for ($index = 0; $index -lt $legacyRecipes.Count; $index++) {
    $legacy = $legacyRecipes[$index]
    $expectedInputs = @(Resolve-Stack $legacy.input $true)
    if ($expectedInputs.Count -eq 0) { throw "Legacy smelting recipe $index resolved to no modern inputs" }
    $expectedOutput = @(Resolve-Stack $legacy.output $false)
    if ($expectedOutput.Count -ne 1) { throw "Legacy smelting recipe $index resolved to $($expectedOutput.Count) outputs" }
    $output = $expectedOutput[0]
    $outputHeat = if (@($legacy.output.PSObject.Properties.Name) -contains 'nbt' -and
        ([string]$legacy.output.nbt) -match 'heat:([0-9]+)') { [int]$Matches[1] } else { 0 }
    if ($outputHeat -gt 0 -and $output.Variant -eq '-') {
        # Runtime diagnostics expose the modern hot-stack component as the
        # semantic variant "hot" and also report its numeric heat.  The old
        # recipe stores the same state as NBT heat, so normalize both views.
        $output.Variant = 'hot'
    }
    $experience = [double]$legacy.experience
    $behaviorKey = (@($expectedInputs | ForEach-Object { "$($_.Id)[$($_.Variant)]" } | Sort-Object) -join ',') +
        "=>$($output.Id)x$([int]$legacy.output.count)[$($output.Variant)]@heat=$outputHeat/xp=" +
        $experience.ToString('R', [Globalization.CultureInfo]::InvariantCulture)

    if ($seenBehaviors.ContainsKey($behaviorKey)) {
        $rows.Add([pscustomobject]@{
            Index=$index;Disposition='COALESCED_IDENTICAL';Input=($expectedInputs | ForEach-Object { "$($_.Id)[$($_.Variant)]" }) -join ','
            Output="$($output.Id)x$([int]$legacy.output.count)[$($output.Variant)]";Heat=$outputHeat;Experience=$experience
            Current="same behavior as legacy#$($seenBehaviors[$behaviorKey])"
        })
        continue
    }
    $seenBehaviors[$behaviorKey] = $index

    if ($index -ge 42 -and $index -le 51) {
        $grade = $index - 42
        $validated = $dustedSteelGrades[$grade]
        if ($null -eq $validated -or $validated.OutputGrade -ne $grade -or $validated.OutputHeat -ne 100) {
            $rows.Add([pscustomobject]@{
                Index=$index;Disposition='DYNAMIC_BEHAVIOR_MISMATCH';Input=($expectedInputs | ForEach-Object { "$($_.Id)[$($_.Variant)]" }) -join ','
                Output="$($output.Id)x$([int]$legacy.output.count)[$($output.Variant)]";Heat=$outputHeat;Experience=$experience
                Current="missing or invalid DUSTED_STEEL_SMELTING runtime proof for grade $grade"
            })
        } else {
            [void]$usedCurrent.Add('reinhardtshbm:smelting_ingot_steel_dusted')
            $rows.Add([pscustomobject]@{
                Index=$index;Disposition='DYNAMIC_EXACT';Input=($expectedInputs | ForEach-Object { "$($_.Id)[$($_.Variant)]" }) -join ','
                Output="$($output.Id)x$([int]$legacy.output.count)[$($output.Variant)]";Heat=$outputHeat;Experience=$experience
                Current="runtime assembly proof preserves grade $grade and applies heat 100"
            })
        }
        continue
    }

    $missingRoutes = [System.Collections.Generic.List[string]]::new()
    $outputMismatches = [System.Collections.Generic.List[string]]::new()
    $xpMismatches = [System.Collections.Generic.List[string]]::new()
    $durationMismatches = [System.Collections.Generic.List[string]]::new()
    $matchedIds = [System.Collections.Generic.List[string]]::new()
    foreach ($input in $expectedInputs) {
        $candidates = @(Get-InputCandidates $input)
        if ($candidates.Count -eq 0) {
            $missingRoutes.Add("$($input.Id)[$($input.Variant)]")
            continue
        }
        $semantic = @($candidates | Where-Object {
            $_.OutputId -ceq $output.Id -and $_.OutputCount -eq [int]$legacy.output.count -and
            $_.OutputVariant -ceq $output.Variant -and $_.OutputHeat -eq $outputHeat
        })
        if ($semantic.Count -eq 0) {
            $outputMismatches.Add("$($input.Id):" + (($candidates | ForEach-Object {
                "$($_.Id)=>$($_.OutputId)x$($_.OutputCount)[$($_.OutputVariant)]@heat=$($_.OutputHeat)"
            }) -join ';'))
            continue
        }
        $timed = @($semantic | Where-Object { $_.CookingTime -eq 200 })
        if ($timed.Count -eq 0) {
            $durationMismatches.Add("$($input.Id):" + (($semantic | ForEach-Object { "$($_.Id)=$($_.CookingTime)t" }) -join ';'))
            continue
        }
        $exact = @($timed | Where-Object { Test-Close $_.Experience $experience })
        $selected = if ($exact.Count -gt 0) { $exact[0] } else { $timed[0] }
        $matchedIds.Add($selected.Id)
        [void]$usedCurrent.Add($selected.Id)
        if ($exact.Count -eq 0) {
            $xpMismatches.Add("$($input.Id):" + (($timed | ForEach-Object {
                "$($_.Id)=$($_.Experience.ToString('R',[Globalization.CultureInfo]::InvariantCulture))"
            }) -join ';'))
        }
    }

    $disposition = if ($missingRoutes.Count -gt 0) {'MISSING_INPUT_ROUTE'}
        elseif ($outputMismatches.Count -gt 0) {'OUTPUT_OR_COMPONENT_MISMATCH'}
        elseif ($durationMismatches.Count -gt 0) {'COOKING_TIME_MISMATCH'}
        elseif ($xpMismatches.Count -gt 0) {'EXPERIENCE_MISMATCH'}
        else {'EXACT'}
    $details = @()
    if ($missingRoutes.Count -gt 0) { $details += 'missing=' + ($missingRoutes -join ';') }
    if ($outputMismatches.Count -gt 0) { $details += 'output=' + ($outputMismatches -join '|') }
    if ($durationMismatches.Count -gt 0) { $details += 'time=' + ($durationMismatches -join '|') }
    if ($xpMismatches.Count -gt 0) { $details += 'xp=' + ($xpMismatches -join '|') }
    if ($matchedIds.Count -gt 0) { $details += 'matched=' + (($matchedIds | Sort-Object -Unique) -join ';') }
    $rows.Add([pscustomobject]@{
        Index=$index;Disposition=$disposition;Input=($expectedInputs | ForEach-Object { "$($_.Id)[$($_.Variant)]" }) -join ','
        Output="$($output.Id)x$([int]$legacy.output.count)[$($output.Variant)]";Heat=$outputHeat;Experience=$experience
        Current=($details -join ' ')
    })
}

$problems = @($rows | Where-Object { $_.Disposition -notin @('EXACT','DYNAMIC_EXACT','COALESCED_IDENTICAL') })
$extras = @($current.Values | Where-Object { -not $usedCurrent.Contains($_.Id) } | Sort-Object Id)
$lines = [System.Collections.Generic.List[string]]::new()
$lines.Add('Latest-upstream complete smelting recipe audit')
$lines.Add("Reference commit: $referenceCommit")
$lines.Add("Legacy registrations: $($legacyRecipes.Count)")
$lines.Add("Unique legacy behaviors after flattening: $($seenBehaviors.Count)")
$lines.Add("Runtime smelting recipes (HBM plus external vanilla/mod recipes): $($current.Count)")
$lines.Add('Legacy furnace time: 200 ticks for every registration')
$lines.Add('Legacy XP values were captured at every GameRegistry.addSmelting call, before 1.7.10 merged them into its output-keyed experience map.')
$lines.Add('')
$lines.Add('Classification totals:')
foreach ($group in @($rows | Group-Object Disposition | Sort-Object Name)) {
    $lines.Add("  $($group.Name): $($group.Count)")
}
$lines.Add('')
$lines.Add("Unresolved mismatches: $($problems.Count)")
foreach ($row in $problems) {
    $lines.Add("  [$($row.Disposition)] legacy#$($row.Index) $($row.Input) => $($row.Output) heat=$($row.Heat) xp=$($row.Experience); $($row.Current)")
}
$lines.Add('')
$lines.Add("Modern-only smelting recipes: $($extras.Count)")
foreach ($recipe in $extras) {
    $input = @($recipe.Inputs | ForEach-Object { "$($_.Id)[$($_.Variant)]" }) -join ','
    $lines.Add("  $($recipe.Id): $input => $($recipe.OutputId)x$($recipe.OutputCount)[$($recipe.OutputVariant)] heat=$($recipe.OutputHeat) xp=$($recipe.Experience) time=$($recipe.CookingTime)")
}
$lines.Add('')
$lines.Add('All classifications:')
foreach ($row in $rows) {
    $lines.Add("  [$($row.Disposition)] legacy#$($row.Index) $($row.Input) => $($row.Output) heat=$($row.Heat) xp=$($row.Experience); $($row.Current)")
}

$outputFile = [IO.Path]::GetFullPath($OutputReport)
[IO.Directory]::CreateDirectory([IO.Path]::GetDirectoryName($outputFile)) | Out-Null
[IO.File]::WriteAllLines($outputFile, $lines, [Text.UTF8Encoding]::new($false))
Write-Host "Smelting recipe audit: $($legacyRecipes.Count) registrations / $($seenBehaviors.Count) unique behaviors, $($problems.Count) unresolved mismatch(es). Report: $outputFile"

if ($FailOnMismatch -and $problems.Count -gt 0) {
    throw "Smelting recipe audit failed with $($problems.Count) unresolved mismatch(es); see $outputFile"
}
