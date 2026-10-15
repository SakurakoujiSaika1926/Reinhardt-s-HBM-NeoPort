param(
    [string]$Manifest = "gradle/verification/latest-upstream-crafting-parity-indices.json",
    [string]$OutputRoot = "src/main/resources/data/reinhardtshbm/recipe/legacy_parity",
    [switch]$RefreshManifest
)

$ErrorActionPreference = "Stop"
$repoRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..'))
$referenceCommit = "608fec4a83a1846864f0d7871f26408aabd3b5fc"

function ConvertTo-OrderedDictionary([object]$Value) {
    if ($null -eq $Value) {
        return $null
    }
    if ($Value -is [System.Collections.IDictionary]) {
        $result = [ordered]@{}
        foreach ($key in $Value.Keys) {
            $result[[string]$key] = ConvertTo-OrderedDictionary $Value[$key]
        }
        return $result
    }
    if ($Value -is [System.Management.Automation.PSCustomObject]) {
        $result = [ordered]@{}
        foreach ($property in $Value.PSObject.Properties) {
            $result[$property.Name] = ConvertTo-OrderedDictionary $property.Value
        }
        return $result
    }
    if ($Value -is [System.Collections.IEnumerable] -and $Value -isnot [string]) {
        return @($Value | ForEach-Object { ConvertTo-OrderedDictionary $_ })
    }
    return $Value
}

function New-ComponentIngredient([string]$ItemId, [System.Collections.IDictionary]$Components) {
    return [ordered]@{
        type = 'neoforge:components'
        items = @($ItemId)
        components = $Components
    }
}

function Convert-CustomDataVariant([string]$Variant) {
    if ($Variant -match '^custom_data:\{([^:}]+):"([^"]*)"\}$') {
        return [ordered]@{ $Matches[1] = $Matches[2] }
    }
    if ($Variant -match '^custom_data:\{([^:}]+):(-?\d+)(?:b)?\}$') {
        return [ordered]@{ $Matches[1] = [int]$Matches[2] }
    }
    throw "Unsupported legacy custom-data variant '$Variant'"
}

function Convert-RouteToIngredient([object]$Route) {
    $id = [string]$Route.Id
    $variant = [string]$Route.Variant
    if ($variant -in @('-', '*', '')) {
        return [ordered]@{ item = $id }
    }
    if ($variant -like 'custom_data:*') {
        return New-ComponentIngredient $id ([ordered]@{
            'minecraft:custom_data' = Convert-CustomDataVariant $variant
        })
    }
    if ($variant -match '^drone_type:(\d+)$') {
        return New-ComponentIngredient $id ([ordered]@{
            'reinhardtshbm:drone_type' = [int]$Matches[1]
        })
    }
    if ($variant -match '^(meta|grade|track|size):(-?\d+)(?:b)?$') {
        return New-ComponentIngredient $id ([ordered]@{
            'minecraft:custom_data' = [ordered]@{ $Matches[1] = [int]$Matches[2] }
        })
    }
    if ($variant -match '^variant:(-?\d+)(?:b)?$') {
        return New-ComponentIngredient $id ([ordered]@{
            'minecraft:custom_data' = [ordered]@{ variant = [int]$Matches[1] }
        })
    }
    if ($variant -match '^damage:(\d+)$') {
        return New-ComponentIngredient $id ([ordered]@{
            'minecraft:damage' = [int]$Matches[1]
        })
    }
    return New-ComponentIngredient $id ([ordered]@{
        'minecraft:custom_data' = [ordered]@{ variant = $variant }
    })
}

function Convert-LegacyIngredient([object]$LegacyIngredient, [int]$RecipeIndex) {
    $converted = [System.Collections.Generic.List[object]]::new()
    $seen = [System.Collections.Generic.HashSet[string]]::new([System.StringComparer]::Ordinal)
    foreach ($leaf in @(Get-LegacyLeaves $LegacyIngredient)) {
        foreach ($route in @(Resolve-LegacyStack $leaf)) {
            # The runtime inventory intentionally enumerates this mod's registry
            # only.  Vanilla routes are resolved by Resolve-VanillaInput and do
            # not appear in $currentItems.
            if ([string]$route.Id -like 'reinhardtshbm:*' -and -not $currentItems.ContainsKey([string]$route.Id)) {
                continue
            }
            $ingredient = Convert-RouteToIngredient $route
            $key = $ingredient | ConvertTo-Json -Depth 20 -Compress
            if ($seen.Add($key)) {
                $converted.Add($ingredient)
            }
        }
    }
    if ($converted.Count -eq 0) {
        $raw = $LegacyIngredient | ConvertTo-Json -Depth 30 -Compress
        throw "Legacy recipe #$RecipeIndex has no registered modern route for ingredient $raw"
    }
    if ($converted.Count -eq 1) {
        return $converted[0]
    }
    return @($converted)
}

function Get-RecipeJsonPath([string]$RecipeId) {
    if (-not $RecipeId.StartsWith('reinhardtshbm:')) {
        return $null
    }
    $path = $RecipeId.Substring('reinhardtshbm:'.Length)
    return Join-Path $repoRoot ("src/main/resources/data/reinhardtshbm/recipe/{0}.json" -f $path)
}

function Add-FallbackResultComponents([System.Collections.IDictionary]$Result, [string]$Variant) {
    if ($Variant -in @('-', '*', '')) {
        return
    }
    if (-not $Result.Contains('components')) {
        $Result.components = [ordered]@{}
    }
    if ($Variant -like 'custom_data:*') {
        $customData = Convert-CustomDataVariant $Variant
        $Result.components['minecraft:custom_data'] = $customData
        if ($customData.Contains('tier')) {
            $Result.components['minecraft:custom_model_data'] = [int]$customData.tier - 1
        }
        return
    }
    if ($Variant -match '^drone_type:(\d+)$') {
        $Result.components['reinhardtshbm:drone_type'] = [int]$Matches[1]
        return
    }
    if ($Variant -match '^meta:(\d+)$') {
        $Result.components['minecraft:custom_data'] = [ordered]@{ meta = [int]$Matches[1] }
        $Result.components['minecraft:custom_model_data'] = [int]$Matches[1]
        return
    }
    if ($Variant -match '^grade:(\d+)$') {
        $Result.components['minecraft:custom_data'] = [ordered]@{ grade = [int]$Matches[1] }
        return
    }
    if ($Variant -match '^damage:(\d+)$') {
        $Result.components['minecraft:damage'] = [int]$Matches[1]
        return
    }
    $Result.components['minecraft:custom_data'] = [ordered]@{ variant = $Variant }
}

function Get-LegacyResult([object]$Legacy) {
    $id = Resolve-ModernOutput $Legacy.output
    $count = [int]$Legacy.output.count
    $variant = Get-ExpectedVariant $Legacy.output
    $candidates = if ($craftingOutputs.ContainsKey($id)) { @($craftingOutputs[$id]) } else { @() }
    $preferred = @($candidates | Where-Object { $_.Variant -ceq $variant } | Sort-Object Recipe)
    if ($preferred.Count -eq 0 -and $variant -eq '-') {
        $preferred = @($candidates | Where-Object { $_.Variant -ceq '-' } | Sort-Object Recipe)
    }
    if ($preferred.Count -eq 0) {
        $preferred = @($candidates | Sort-Object Recipe)
    }

    foreach ($candidate in $preferred) {
        $sourcePath = Get-RecipeJsonPath $candidate.Recipe
        if ($null -eq $sourcePath -or -not (Test-Path -LiteralPath $sourcePath -PathType Leaf)) {
            continue
        }
        $source = ConvertTo-OrderedDictionary (Get-Content -LiteralPath $sourcePath -Raw | ConvertFrom-Json)
        if (-not $source.Contains('result') -or -not ($source.result -is [System.Collections.IDictionary])) {
            continue
        }
        $result = ConvertTo-OrderedDictionary $source.result
        $result.id = $id
        $result.count = $count
        # A source recipe is also used as the component schema template when
        # the requested legacy subtype has no current exact output.  Reapply
        # the requested subtype so tier 2/3 and other flattened variants do
        # not accidentally inherit the template's tier-1 payload.
        if ($variant -notin @('-', '*', '')) {
            Add-FallbackResultComponents $result $variant
        }
        return $result
    }

    $fallback = [ordered]@{ id = $id; count = $count }
    Add-FallbackResultComponents $fallback $variant
    return $fallback
}

function Convert-LegacyRecipe([object]$Legacy) {
    $result = Get-LegacyResult $Legacy
    if (Test-LegacyIsShaped $Legacy) {
        $normalized = Get-NormalizedLegacyShaped $Legacy
        $key = [ordered]@{}
        $ingredientSymbols = @{}
        $symbols = @('A','B','C','D','E','F','G','H','I')
        $nextSymbol = 0
        $pattern = [System.Collections.Generic.List[string]]::new()
        for ($y = 0; $y -lt $normalized.Height; $y++) {
            $row = ''
            for ($x = 0; $x -lt $normalized.Width; $x++) {
                $slot = $normalized.Slots[$y * $normalized.Width + $x]
                if ($null -eq $slot) {
                    $row += ' '
                    continue
                }
                $ingredient = Convert-LegacyIngredient $slot ([int]$Legacy.index)
                $signature = $ingredient | ConvertTo-Json -Depth 30 -Compress
                if (-not $ingredientSymbols.ContainsKey($signature)) {
                    if ($nextSymbol -ge $symbols.Count) {
                        throw "Legacy shaped recipe #$($Legacy.index) uses more than nine unique ingredients"
                    }
                    $symbol = $symbols[$nextSymbol++]
                    $ingredientSymbols[$signature] = $symbol
                    $key[$symbol] = $ingredient
                }
                $row += $ingredientSymbols[$signature]
            }
            $pattern.Add($row)
        }
        return [ordered]@{
            type = 'minecraft:crafting_shaped'
            category = 'misc'
            pattern = @($pattern)
            key = $key
            result = $result
        }
    }

    $ingredients = [System.Collections.Generic.List[object]]::new()
    foreach ($slot in @(Get-LegacySlots $Legacy)) {
        if ($null -ne $slot) {
            $ingredients.Add((Convert-LegacyIngredient $slot ([int]$Legacy.index)))
        }
    }
    return [ordered]@{
        type = 'minecraft:crafting_shapeless'
        category = 'misc'
        ingredients = @($ingredients)
        result = $result
    }
}

Push-Location $repoRoot
try {
    . (Join-Path $PSScriptRoot 'audit-latest-upstream-crafting-recipes.ps1')

    $manifestPath = [System.IO.Path]::GetFullPath($Manifest)
    if ($RefreshManifest -or -not (Test-Path -LiteralPath $manifestPath -PathType Leaf)) {
        $indices = @($problems | Select-Object -ExpandProperty Index | Sort-Object -Unique)
        $manifestData = [ordered]@{
            referenceCommit = $referenceCommit
            count = $indices.Count
            indices = $indices
        }
        [System.IO.Directory]::CreateDirectory([System.IO.Path]::GetDirectoryName($manifestPath)) | Out-Null
        [System.IO.File]::WriteAllText(
                $manifestPath,
                ($manifestData | ConvertTo-Json -Depth 10) + [Environment]::NewLine,
                [System.Text.UTF8Encoding]::new($false))
    }

    $manifestData = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
    if ($manifestData.referenceCommit -cne $referenceCommit) {
        throw "Crafting parity manifest commit '$($manifestData.referenceCommit)' does not match '$referenceCommit'"
    }
    $targetIndices = @($manifestData.indices | ForEach-Object { [int]$_ })
    if ($targetIndices.Count -ne [int]$manifestData.count) {
        throw "Crafting parity manifest count does not match its index list"
    }
    $legacyByIndex = @{}
    foreach ($legacy in $legacyRecipes) { $legacyByIndex[[int]$legacy.index] = $legacy }

    $outputDirectory = [System.IO.Path]::GetFullPath($OutputRoot)
    [System.IO.Directory]::CreateDirectory($outputDirectory) | Out-Null
    # This directory is generator-owned. Remove only the generator's own
    # legacy_*.json files so mapping changes cannot leave stale duplicate
    # recipes behind under an old flattened output name.
    Get-ChildItem -LiteralPath $outputDirectory -Filter 'legacy_*.json' -File |
        Remove-Item -Force
    $written = [System.Collections.Generic.List[string]]::new()
    $recipeSignatures = [System.Collections.Generic.HashSet[string]]::new([System.StringComparer]::Ordinal)
    foreach ($index in $targetIndices) {
        if (-not $legacyByIndex.ContainsKey($index)) {
            throw "Crafting parity manifest refers to missing legacy recipe #$index"
        }
        $legacy = $legacyByIndex[$index]
        $disposition = Get-RecipeDisposition $legacy
        if ($disposition -in @('DYNAMIC','RETIRED_SYSTEM','OBSOLETE_METADATA','CONFIG_GATED','VANILLA_REPLACEMENT','SHADOWED_LEGACY_DUPLICATE')) {
            throw "Crafting parity manifest unexpectedly includes #$index with disposition $disposition"
        }
        # A mapping correction or a hand-maintained recipe may make a former
        # parity fallback unnecessary. Do not emit a second recipe when the
        # current runtime already has a semantic match outside this generated
        # directory.
        $auditRow = $rows | Where-Object Index -eq $index | Select-Object -First 1
        $nativeMatches = if ($null -ne $auditRow -and $auditRow.SemanticMatches) {
            @(([string]$auditRow.SemanticMatches).Split(';') | Where-Object {
                $_ -and -not $_.StartsWith('reinhardtshbm:legacy_parity/')
            })
        } else { @() }
        if ($nativeMatches.Count -gt 0) {
            continue
        }
        $recipe = Convert-LegacyRecipe $legacy
        # Several upstream registrations are semantically identical after
        # flattening (including a few recipes duplicated verbatim in Java).
        # One datapack recipe represents all of those registrations without
        # duplicating JEI entries or tripping the repository duplicate guard.
        $recipeSignature = $recipe | ConvertTo-Json -Depth 50 -Compress
        if (-not $recipeSignatures.Add($recipeSignature)) {
            continue
        }
        $modernId = Resolve-ModernOutput $legacy.output
        if ($modernId -like 'reinhardtshbm:*' -and -not $currentItems.ContainsKey($modernId)) {
            throw "Legacy recipe #$index output '$modernId' is not registered"
        }
        $safeName = ($modernId -replace '^[^:]+:', '') -replace '[^a-z0-9_./-]', '_' -replace '/', '_'
        $fileName = ('legacy_{0:d4}_{1}.json' -f $index, $safeName)
        $target = Join-Path $outputDirectory $fileName
        [System.IO.File]::WriteAllText(
                $target,
                ($recipe | ConvertTo-Json -Depth 50) + [Environment]::NewLine,
                [System.Text.UTF8Encoding]::new($false))
        $written.Add($target)
    }

    Write-Host "Generated $($written.Count) latest-upstream crafting parity recipe(s) in $outputDirectory"
} finally {
    Pop-Location
}
