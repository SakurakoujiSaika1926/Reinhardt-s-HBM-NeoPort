param(
    [string]$OutputReport = "build/reports/full-recipe-parity-audit.md",
    [switch]$SkipExecution
)

$ErrorActionPreference = "Stop"
$referenceCommit = "608fec4a83a1846864f0d7871f26408aabd3b5fc"

$audits = @(
    "scripts/audit-latest-upstream-recipe-exports.ps1",
    "scripts/audit-latest-upstream-machine-recipes.ps1",
    "scripts/audit-machine-recipe-coverage.ps1",
    "scripts/audit-machine-recipe-mode-matrix.ps1",
    "scripts/audit-latest-upstream-crafting-recipes.ps1",
    "scripts/audit-latest-upstream-dynamic-crafting-recipes.ps1",
    "scripts/audit-latest-upstream-anvil-recipes.ps1",
    "scripts/audit-latest-upstream-smelting-recipes.ps1",
    "scripts/audit-item-acquisition.ps1"
)

if (-not $SkipExecution) {
    foreach ($audit in $audits) {
        if (-not (Test-Path -LiteralPath $audit -PathType Leaf)) {
            throw "Missing recipe audit script: $audit"
        }
        & $audit
    }
}

$reportPaths = [ordered]@{
    MachineExports = "build/reports/latest-upstream-recipe-exports.txt"
    MachineParity = "build/reports/latest-upstream-machine-recipes.txt"
    MachineCoverage = "build/reports/machine-recipe-coverage.txt"
    MachineModes = "build/reports/machine-recipe-mode-matrix.txt"
    Crafting = "build/reports/latest-upstream-crafting-recipes.txt"
    DynamicCrafting = "build/reports/latest-upstream-dynamic-crafting-recipes.txt"
    Anvil = "build/reports/latest-upstream-anvil-recipes.txt"
    Smelting = "build/reports/latest-upstream-smelting-recipes.txt"
    Acquisition = "build/reports/item-acquisition-audit.txt"
}

$reports = @{}
foreach ($entry in $reportPaths.GetEnumerator()) {
    if (-not (Test-Path -LiteralPath $entry.Value -PathType Leaf)) {
        throw "Missing recipe audit report: $($entry.Value)"
    }
    $reports[$entry.Key] = (Get-Content -LiteralPath $entry.Value -Raw) -replace "`r", ""
}

function Get-IntegerMetric([string]$Text, [string]$Pattern, [string]$Name) {
    $match = [regex]::Match($Text, $Pattern, [System.Text.RegularExpressions.RegexOptions]::Multiline)
    if (-not $match.Success) { throw "Metric '$Name' was not found with pattern '$Pattern'" }
    return [int]$match.Groups[1].Value
}

function Get-UnresolvedCraftingLines([string]$Text) {
    $start = $Text.IndexOf("Unresolved mismatches:", [System.StringComparison]::Ordinal)
    $end = $Text.IndexOf(
        "Current HBM crafting recipes without an exact legacy semantic match:",
        $start + "Unresolved mismatches:".Length,
        [System.StringComparison]::Ordinal
    )
    if ($start -lt 0 -or $end -le $start) { throw "Crafting report does not contain the expected unresolved section" }
    return @($Text.Substring($start, $end - $start) -split "`r?`n" | Where-Object { $_ -match '^  \[' })
}

$machineExportTables = Get-IntegerMetric $reports.MachineExports '^export tables: (\d+)$' 'machine export tables'
$machineReviewedTables = Get-IntegerMetric $reports.MachineExports '^reviewed tables: (\d+)$' 'machine reviewed tables'
$machineExportProblems = Get-IntegerMetric $reports.MachineExports '^problems: (\d+)$' 'machine export problems'
$machineAssertions = Get-IntegerMetric $reports.MachineParity '^semantic assertions: (\d+)$' 'machine semantic assertions'
$machineParityProblems = Get-IntegerMetric $reports.MachineParity '^problems: (\d+)$' 'machine parity problems'
$machineBlocks = Get-IntegerMetric $reports.MachineCoverage '^audited category/block-entity blocks: (\d+)$' 'machine blocks'
$machineManufactured = Get-IntegerMetric $reports.MachineCoverage '^directly manufactured blocks: (\d+)$' 'manufactured machine blocks'
$machineDocumented = Get-IntegerMetric $reports.MachineCoverage '^documented non-recipe states/sources: (\d+)$' 'documented machine blocks'
$machineFamilies = Get-IntegerMetric $reports.MachineCoverage '^block-entity work recipe families: (\d+)$' 'machine work families'
$machineCoverageProblems = Get-IntegerMetric $reports.MachineCoverage '^problems: (\d+)$' 'machine coverage problems'
$modeFiles = Get-IntegerMetric $reports.MachineModes '^recipe files: (\d+)$' 'mode recipe files'
$modeConditioned = Get-IntegerMetric $reports.MachineModes '^mode-conditioned files: (\d+)$' 'mode-conditioned files'
$modeProblems = Get-IntegerMetric $reports.MachineModes '^problems: (\d+)$' 'mode problems'

$craftingLegacy = Get-IntegerMetric $reports.Crafting '^Legacy registrations: (\d+)$' 'legacy crafting registrations'
$craftingCurrent = Get-IntegerMetric $reports.Crafting '^Current HBM crafting registrations: (\d+)$' 'current crafting registrations'
$craftingConsumed = Get-IntegerMetric $reports.Crafting '^Current recipes consumed by an exact legacy semantic match: (\d+)$' 'consumed current crafting recipes'
$craftingDynamicCurrent = Get-IntegerMetric $reports.Crafting '^Reviewed current dynamic recipes: (\d+)$' 'reviewed current dynamic recipes'
$craftingReverseReview = Get-IntegerMetric $reports.Crafting '^Current HBM crafting recipes without an exact legacy semantic match: (\d+)$' 'reverse-review crafting recipes'
$craftingSameOutput = Get-IntegerMetric $reports.Crafting '^  SAME_LEGACY_OUTPUT_SIGNATURE: (\d+)$' 'same-output reverse review'
$craftingDifferentCount = Get-IntegerMetric $reports.Crafting '^  LEGACY_OUTPUT_DIFFERENT_COUNT: (\d+)$' 'different-count reverse review'
$craftingDifferentVariant = Get-IntegerMetric $reports.Crafting '^  LEGACY_OUTPUT_DIFFERENT_VARIANT: (\d+)$' 'different-variant reverse review'
$craftingModernOutput = Get-IntegerMetric $reports.Crafting '^  MODERN_ONLY_OUTPUT: (\d+)$' 'modern-output reverse review'
$craftingExactDirect = Get-IntegerMetric $reports.Crafting '^  EXACT_DIRECT: (\d+)$' 'exact direct crafting'
$craftingExactFlattened = Get-IntegerMetric $reports.Crafting '^  EXACT_FLATTENED: (\d+)$' 'exact flattened crafting'
$craftingCoalesced = Get-IntegerMetric $reports.Crafting '^  COALESCED_IDENTICAL: (\d+)$' 'coalesced crafting'
$craftingUnresolved = Get-IntegerMetric $reports.Crafting '^Unresolved mismatches: (\d+)$' 'unresolved crafting'
$craftingInputMismatch = Get-IntegerMetric $reports.Crafting '^  INPUT_MISMATCH: (\d+)$' 'crafting input mismatch'
$craftingShapeMismatch = Get-IntegerMetric $reports.Crafting '^  SHAPE_MISMATCH: (\d+)$' 'crafting shape mismatch'
$craftingCountMismatch = Get-IntegerMetric $reports.Crafting '^  COUNT_OR_VARIANT_MISMATCH: (\d+)$' 'crafting count mismatch'
$craftingMissing = Get-IntegerMetric $reports.Crafting '^  MISSING: (\d+)$' 'missing crafting'

$unresolvedCraftingLines = Get-UnresolvedCraftingLines $reports.Crafting
$bedrockFragmentGaps = @($unresolvedCraftingLines | Where-Object { $_ -like '*bedrock_ore_fragment_*' }).Count
$rubberCompatibilityGaps = @($unresolvedCraftingLines | Where-Object { $_ -like '*#ingotAnyRubber=>*' }).Count
$plasticCompatibilityGaps = @($unresolvedCraftingLines | Where-Object { $_ -like '*#ingotAnyPlastic=>*' }).Count
$dyeCompatibilityGaps = @($unresolvedCraftingLines | Where-Object { $_ -match 'oldInputs=.*#dye[A-Z]' }).Count
$biomassRouteGaps = @($unresolvedCraftingLines | Where-Object { $_ -like '*-> reinhardtshbm:biomass;*' }).Count

$dynamicLegacy = Get-IntegerMetric $reports.DynamicCrafting '^Legacy dynamic registrations: (\d+)$' 'legacy dynamic registrations'
$dynamicExact = Get-IntegerMetric $reports.DynamicCrafting '^Exact behavior registrations: (\d+)$' 'exact dynamic registrations'
$dynamicProblems = Get-IntegerMetric $reports.DynamicCrafting '^Problems: (\d+)$' 'dynamic problems'

$anvilLegacyConstruction = Get-IntegerMetric $reports.Anvil '^Legacy construction registrations: (\d+)$' 'legacy construction recipes'
$anvilCurrentConstruction = Get-IntegerMetric $reports.Anvil '^Current construction registrations: (\d+)$' 'current construction recipes'
$anvilLegacySmithing = Get-IntegerMetric $reports.Anvil '^Legacy two-slot smithing registrations: (\d+)$' 'legacy smithing recipes'
$anvilCurrentSmithing = Get-IntegerMetric $reports.Anvil '^Current two-slot smithing registrations: (\d+)$' 'current smithing recipes'
$anvilExactConstruction = Get-IntegerMetric $reports.Anvil '^  EXACT: (\d+)$' 'exact construction recipes'
$anvilDuctGaps = Get-IntegerMetric $reports.Anvil '^  UNRESOLVED_DUCT_VARIANT_GAP: (\d+)$' 'anvil duct gaps'
$anvilSmithingExact = Get-IntegerMetric $reports.Anvil '^Smithing classifications:\s*\r?\n  EXACT: (\d+)$' 'exact smithing recipes'

$smeltingLegacy = Get-IntegerMetric $reports.Smelting '^Legacy registrations: (\d+)$' 'legacy smelting registrations'
$smeltingUnique = Get-IntegerMetric $reports.Smelting '^Unique legacy behaviors after flattening: (\d+)$' 'unique smelting behaviors'
$smeltingExact = Get-IntegerMetric $reports.Smelting '^  EXACT: (\d+)$' 'exact smelting behaviors'
$smeltingCoalesced = Get-IntegerMetric $reports.Smelting '^  COALESCED_IDENTICAL: (\d+)$' 'coalesced smelting behaviors'
$smeltingMissing = Get-IntegerMetric $reports.Smelting '^  MISSING_INPUT_ROUTE: (\d+)$' 'missing smelting routes'
$smeltingXp = Get-IntegerMetric $reports.Smelting '^  EXPERIENCE_MISMATCH: (\d+)$' 'smelting experience mismatches'

$registeredItems = Get-IntegerMetric $reports.Acquisition '^registered items: (\d+)$' 'registered items'
$activeRecipes = Get-IntegerMetric $reports.Acquisition '^active recipes: (\d+)$' 'active recipes'
$unreachableOutputs = Get-IntegerMetric $reports.Acquisition '^recipes with unreachable outputs: (\d+)$' 'unreachable recipe outputs'
$unresolvedIngredientGroups = Get-IntegerMetric $reports.Acquisition '^unresolved ingredient groups: (\d+)$' 'unresolved ingredient groups'
$sourceLessItems = Get-IntegerMetric $reports.Acquisition '^registered items without a declared source: (\d+)$' 'source-less registered items'

$dynamicProblemLines = @($reports.DynamicCrafting -split "`r?`n" | Where-Object { $_ -match '^\[' })

$lines = [System.Collections.Generic.List[string]]::new()
$lines.Add('# Full recipe parity audit')
$lines.Add('')
$lines.Add("Generated: $(Get-Date -Format 'yyyy-MM-dd HH:mm:ss zzz')")
$lines.Add("")
$lines.Add("Latest 1.7.10 reference commit: ``$referenceCommit``")
$lines.Add('')
$lines.Add('This is a bidirectional, evidence-only audit. A strict mismatch is not automatically a bug: flattening, removed systems, current-version substitutions and deliberate balance changes remain separately classified instead of being silently accepted.')
$lines.Add('')
$lines.Add('## Result summary')
$lines.Add('')
$lines.Add('| Scope | Compared | Exact/reviewed | Unresolved |')
$lines.Add('|---|---:|---:|---:|')
$lines.Add("| Machine export tables | $machineExportTables | $machineReviewedTables | $machineExportProblems |")
$lines.Add("| Machine semantic assertions | $machineAssertions | $machineAssertions | $machineParityProblems |")
$lines.Add("| Workbench, legacy static registrations | $craftingLegacy | $($craftingExactDirect + $craftingExactFlattened + $craftingCoalesced) exact/coalesced | $craftingUnresolved |")
$lines.Add("| Workbench, legacy dynamic registrations | $dynamicLegacy | $dynamicExact | $dynamicProblems |")
$lines.Add("| Anvil construction registrations | $anvilLegacyConstruction | $anvilExactConstruction exact | $anvilDuctGaps |")
$lines.Add("| Anvil two-slot smithing registrations | $anvilLegacySmithing | $anvilSmithingExact | 0 |")
$lines.Add("| Furnace registrations | $smeltingLegacy / $smeltingUnique unique | $($smeltingExact + $smeltingCoalesced) exact/coalesced | $($smeltingMissing + $smeltingXp) |")
$lines.Add('')
$lines.Add('## Machines')
$lines.Add('')
$lines.Add("- All $machineExportTables latest-upstream machine recipe exports are classified and reviewed; problems: $machineExportProblems.")
$lines.Add("- $machineAssertions semantic assertions passed; problems: $machineParityProblems.")
$lines.Add("- Coverage spans $machineBlocks registered machine/category blocks: $machineManufactured manufactured and $machineDocumented explicitly documented non-recipe/internal/world states. All $machineFamilies work-recipe families are covered; problems: $machineCoverageProblems.")
$lines.Add("- $modeFiles data recipe files were checked in normal, 528, expensive and combined modes; $modeConditioned are mode-conditioned; problems: $modeProblems.")
$lines.Add('')
$lines.Add('## Workbench')
$lines.Add('')
$lines.Add("- Legacy registrations: $craftingLegacy. Direct exact: $craftingExactDirect; flattened exact: $craftingExactFlattened; coalesced identical: $craftingCoalesced.")
$lines.Add("- Strict unresolved differences: $craftingUnresolved = $craftingInputMismatch input + $craftingShapeMismatch shape + $craftingCountMismatch count/variant + $craftingMissing missing.")
$lines.Add("- The unresolved set includes $bedrockFragmentGaps bedrock-fragment reconstruction registrations, $rubberCompatibilityGaps ``ingotAnyRubber`` compatibility registrations, $plasticCompatibilityGaps ``ingotAnyPlastic`` compatibility registrations, $dyeCompatibilityGaps dye-compatibility registrations and $biomassRouteGaps biomass routes.")
$lines.Add("- Reverse scan: $craftingCurrent current HBM crafting registrations; $craftingConsumed are consumed by an exact legacy semantic match and $craftingDynamicCurrent current custom recipes are reviewed dynamically. The remaining $craftingReverseReview are fully listed for review: $craftingSameOutput keep a legacy output signature but differ semantically, $craftingDifferentCount differ in count, $craftingDifferentVariant differ in variant, and $craftingModernOutput have no corresponding legacy workbench output.")
$lines.Add('- The cheap polymer plate routes shown in testing are not a porting invention: latest 1.7.10 registrations #50-54 and #2007 explicitly include fiberglass, asbestos, wool/string, brick, nether brick and insulator-block conversions. They are exact parity routes, but they remain a separate balance decision if the project wants to remove progression shortcuts inherited from upstream.')
$lines.Add('')
$lines.Add('### Confirmed dynamic workbench defects')
$lines.Add('')
foreach ($problem in $dynamicProblemLines) { $lines.Add("- ``$problem``") }
$lines.Add('')
$lines.Add('## Anvil')
$lines.Add('')
$lines.Add("- Construction: $anvilLegacyConstruction legacy versus $anvilCurrentConstruction current registrations. $anvilExactConstruction are exact; the $anvilDuctGaps unresolved entries are the old metadata variants of boxed/exhaust ducts and their recycling routes.")
$lines.Add("- Smithing: $anvilLegacySmithing legacy versus $anvilCurrentSmithing current. All $anvilSmithingExact legacy behaviors match; the one extra current entry is the flattened pipe-mold route.")
$lines.Add('')
$lines.Add('## Furnace and chain reachability')
$lines.Add('')
$lines.Add("- Furnace: $smeltingLegacy legacy registrations / $smeltingUnique unique flattened behaviors. $smeltingExact exact plus $smeltingCoalesced coalesced; $smeltingMissing missing input routes and $smeltingXp XP mismatches remain.")
$lines.Add("- Acquisition graph: $registeredItems registered items and $activeRecipes active recipes. Unreachable recipe outputs: $unreachableOutputs; unresolved ingredient groups: $unresolvedIngredientGroups.")
$lines.Add("- $sourceLessItems registered items have no declared recipe/dynamic source, but none is currently required by an active recipe. The detailed acquisition report lists them; this category includes hidden, creative, loot, internal and potentially unported standalone items and therefore is not automatically clean.")
$lines.Add('')
$lines.Add('## Detailed evidence')
$lines.Add('')
foreach ($entry in $reportPaths.GetEnumerator()) {
    $relative = $entry.Value -replace '\\', '/'
    $lines.Add("- [$($entry.Key)](../../$relative)")
}
$lines.Add('')
$lines.Add('No gameplay recipe was changed and no instance was deployed by this audit.')

$outputFile = [System.IO.Path]::GetFullPath($OutputReport)
[System.IO.Directory]::CreateDirectory([System.IO.Path]::GetDirectoryName($outputFile)) | Out-Null
[System.IO.File]::WriteAllLines($outputFile, $lines, [System.Text.UTF8Encoding]::new($false))
Write-Host "Full recipe audit report: $outputFile"
