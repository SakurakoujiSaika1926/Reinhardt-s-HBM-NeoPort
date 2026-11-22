param(
    [string]$ProjectRoot = ".",
    [string]$LegacyRoot = "",
    [string]$OutputReport = "build/reports/legacy-space-dimension-port.txt",
    [switch]$FailOnIncomplete
)

$ErrorActionPreference = "Stop"

function Resolve-Root([string]$Path, [string]$Base) {
    $candidate = if ([IO.Path]::IsPathRooted($Path)) { $Path } else { Join-Path $Base $Path }
    return (Resolve-Path -LiteralPath $candidate).Path
}

function Remove-JavaComments([string]$Source) {
    $withoutBlocks = [regex]::Replace($Source, '(?s)/\*.*?\*/', '')
    return [regex]::Replace($withoutBlocks, '(?m)//.*$', '')
}

function Normalize-StructurePath([string]$Path) {
    $normalized = $Path.Replace('\', '/').ToLowerInvariant()
    foreach ($suffix in 'a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'i', 'j') {
        $normalized = $normalized.Replace("ntmruins$suffix.nbt", "ntmruins_$suffix.nbt")
    }
    return $normalized
}

function Get-Sha256([string]$Path) {
    $stream = [IO.File]::OpenRead($Path)
    try {
        $sha256 = [Security.Cryptography.SHA256]::Create()
        try {
            return ([BitConverter]::ToString($sha256.ComputeHash($stream))).Replace('-', '')
        } finally {
            $sha256.Dispose()
        }
    } finally {
        $stream.Dispose()
    }
}

function Relative-StructurePath([string]$Root, [System.IO.FileInfo]$File) {
    return Normalize-StructurePath $File.FullName.Substring($Root.Length).TrimStart('\', '/')
}

$project = Resolve-Root $ProjectRoot (Get-Location).Path
if ([string]::IsNullOrWhiteSpace($LegacyRoot)) {
    # Keep this script ASCII-only so Windows PowerShell 5.1 can load it even
    # when the parent directory's localized name is encoded with a legacy code
    # page.  The source checkout itself has a stable repository directory name.
    $workspaceRoot = (Resolve-Path -LiteralPath (Join-Path $project '..\..')).Path
    $candidates = @(Get-ChildItem -LiteralPath $workspaceRoot -Directory -Recurse -ErrorAction Stop |
            Where-Object Name -eq 'Hbm-s-Nuclear-Tech-GIT-space-travel-twopointfive')
    if ($candidates.Count -ne 1) {
        throw "Expected exactly one pinned Space Travel source checkout below $workspaceRoot, found $($candidates.Count). Pass -LegacyRoot explicitly to choose it."
    }
    $legacy = $candidates[0].FullName
} else {
    $legacy = Resolve-Root $LegacyRoot $project
}
$problems = [System.Collections.Generic.List[string]]::new()
$checks = [System.Collections.Generic.List[string]]::new()

function Require-File([string]$Path, [string]$Label) {
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) {
        $problems.Add("Missing ${Label}: $Path")
        return $false
    }
    return $true
}

function Require-SourceFragments([string]$Path, [string[]]$Fragments, [string]$Label) {
    if (-not (Require-File $Path $Label)) { return }
    $source = Get-Content -LiteralPath $Path -Raw
    foreach ($fragment in $Fragments) {
        if (-not $source.Contains($fragment)) {
            $problems.Add("$Label lost required contract: $fragment")
        }
    }
}

$legacyPlanetGen = Join-Path $legacy 'src/main/java/com/hbm/world/PlanetGen.java'
$currentBlocks = Join-Path $project 'src/main/java/com/reinhardt/hbm/registry/HbmBlocks.java'
$terrainProfiles = Join-Path $project 'src/main/java/com/reinhardt/hbm/worldgen/dimension/CelestialTerrainProfile.java'
$population = Join-Path $project 'src/main/java/com/reinhardt/hbm/worldgen/dimension/LegacyCelestialPopulation.java'
$carvers = Join-Path $project 'src/main/java/com/reinhardt/hbm/worldgen/dimension/LegacyCelestialCarvers.java'
$selection = Join-Path $project 'src/main/java/com/reinhardt/hbm/worldgen/structure/HbmLegacyStructureSelection.java'
$mainMod = Join-Path $project 'src/main/java/com/reinhardt/hbm/ReinhardtsHBM.java'

foreach ($required in @($legacyPlanetGen, $currentBlocks, $terrainProfiles, $population, $carvers, $selection, $mainMod)) {
    Require-File $required 'space-dimension audit input' | Out-Null
}

$dimensionMap = [ordered]@{
    moonDimension = 'mun'
    dunaDimension = 'duna'
    ikeDimension = 'ike'
    eveDimension = 'eve'
    dresDimension = 'dres'
    mohoDimension = 'moho'
    minmusDimension = 'minmus'
    laytheDimension = 'laythe'
    orbitDimension = 'orbit'
    tektoDimension = 'tekto'
    thatmoDimension = 'thatmo'
}

if (Test-Path -LiteralPath $legacyPlanetGen) {
    $planetGen = Remove-JavaComments (Get-Content -LiteralPath $legacyPlanetGen -Raw)
    $oldRegistered = [regex]::Matches($planetGen, 'registerDimension\(SpaceConfig\.([A-Za-z0-9_]+),') |
        ForEach-Object { $_.Groups[1].Value }
    $expectedLegacy = @($dimensionMap.Keys)
    foreach ($name in $expectedLegacy) {
        if ($oldRegistered -notcontains $name) {
            $problems.Add("Pinned Space Travel PlanetGen no longer registers $name; update the migration contract deliberately.")
        }
    }
    foreach ($name in $oldRegistered | Sort-Object -Unique) {
        if ($expectedLegacy -notcontains $name) {
            $problems.Add("Pinned Space Travel PlanetGen registers uncontracted dimension $name.")
        }
    }
    $checks.Add("legacy dimensions=$($oldRegistered.Count)")
}

$dimensionRoot = Join-Path $project 'src/main/resources/data/reinhardtshbm/dimension'
$dimensionTypeRoot = Join-Path $project 'src/main/resources/data/reinhardtshbm/dimension_type'
foreach ($body in $dimensionMap.Values) {
    $dimensionFile = Join-Path $dimensionRoot "$body.json"
    $typeFile = Join-Path $dimensionTypeRoot "$body.json"
    if (Require-File $dimensionFile "dimension definition for $body") {
        try {
            $json = Get-Content -LiteralPath $dimensionFile -Raw | ConvertFrom-Json
            if ($json.type -ne "reinhardtshbm:$body") {
                $problems.Add("Dimension $body must use dimension type reinhardtshbm:$body, found $($json.type).")
            }
            if ($json.generator.type -ne 'reinhardtshbm:celestial') {
                $problems.Add("Dimension $body must use the celestial chunk generator.")
            }
            if ($json.generator.profile -ne $body) {
                $problems.Add("Dimension $body must select celestial profile $body, found $($json.generator.profile).")
            }
        } catch {
            $problems.Add("Invalid dimension JSON for ${body}: $($_.Exception.Message)")
        }
    }
    Require-File $typeFile "dimension type for $body" | Out-Null
}
$dimensionFiles = @(Get-ChildItem -LiteralPath $dimensionRoot -Filter '*.json' -File -ErrorAction SilentlyContinue | ForEach-Object BaseName | Sort-Object)
$expectedDimensionFiles = @($dimensionMap.Values | Sort-Object)
if (($expectedDimensionFiles -join ',') -ne ($dimensionFiles -join ',')) {
    $problems.Add("Dimension definition set differs from the 11-body Space Travel contract: $($dimensionFiles -join ', ')")
}
$checks.Add("modern dimensions=$($dimensionFiles.Count)")

Require-SourceFragments $terrainProfiles @($dimensionMap.Values | ForEach-Object { '"' + $_ + '"' }) 'CelestialTerrainProfile'
Require-SourceFragments $population @('case MUN', 'case DUNA', 'case IKE', 'case EVE', 'case DRES', 'case MOHO', 'case MINMUS', 'case LAYTHE', 'case TEKTO', 'case THATMO, ORBIT') 'LegacyCelestialPopulation'
Require-SourceFragments $carvers @('case MUN', 'case DUNA', 'case IKE', 'case EVE', 'case DRES', 'case MOHO', 'case MINMUS', 'case LAYTHE', 'case TEKTO', 'case THATMO') 'LegacyCelestialCarvers'
Require-SourceFragments $mainMod @('HbmLegacyStructureSelection.validateTemplates()') 'common setup'

# All legacy dimension generator block references must resolve to an explicit
# modern registry constant.  The two entries below are intentional flattening
# aliases: the old cinnabar typo was corrected, and the old metadata resource
# stone has been split into individually registered variants.
$legacyDimensionSourceRoot = Join-Path $legacy 'src/main/java/com/hbm/dim'
if ((Test-Path -LiteralPath $legacyDimensionSourceRoot -PathType Container) -and (Test-Path -LiteralPath $currentBlocks)) {
    $aliases = @{
        'ore_cinnebar' = @('ORE_CINNABAR')
        'stone_resource' = @(
            'STONE_RESOURCE_SULFUR', 'STONE_RESOURCE_ASBESTOS', 'STONE_RESOURCE_HEMATITE',
            'STONE_RESOURCE_MALACHITE', 'STONE_RESOURCE_LIMESTONE', 'STONE_RESOURCE_BAUXITE',
            'STONE_RESOURCE_CONGLOMERATE', 'STONE_RESOURCE_CALCIUM'
        )
    }
    $legacyReferences = [System.Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
    foreach ($java in Get-ChildItem -LiteralPath $legacyDimensionSourceRoot -Filter '*.java' -File -Recurse) {
        foreach ($match in [regex]::Matches((Remove-JavaComments (Get-Content -LiteralPath $java.FullName -Raw)), 'ModBlocks\.([A-Za-z0-9_]+)')) {
            [void]$legacyReferences.Add($match.Groups[1].Value)
        }
    }
    $modernBlockSource = Get-Content -LiteralPath $currentBlocks -Raw
    $modernPopulationSource = Remove-JavaComments (Get-Content -LiteralPath $population -Raw)
    foreach ($legacyReference in $legacyReferences) {
        if ($legacyReference -eq 'stone_depth') {
            # High-version worlds use vanilla deepslate for the legacy depth-rock
            # shell instead of registering the obsolete duplicate filler block.
            if ($modernPopulationSource -notmatch 'else\s+if\s*\(distance\s*\+\s*random\.nextInt\(2\)\s*<=\s*size\)\s*\{\s*level\.setBlock\(pos,\s*Blocks\.DEEPSLATE\.defaultBlockState\(\),\s*SET_FLAGS\);\s*\}') {
                $problems.Add('Legacy dimension block stone_depth is no longer replaced by the modern vanilla deepslate shell.')
            }
            continue
        }
        $expectedConstants = if ($aliases.ContainsKey($legacyReference)) { $aliases[$legacyReference] } else { @($legacyReference.ToUpperInvariant()) }
        foreach ($constant in $expectedConstants) {
            if ($modernBlockSource -notmatch "\b$constant\b") {
                $problems.Add("Legacy dimension block $legacyReference has no modern HbmBlocks.$constant registration.")
            }
        }
    }
    $checks.Add("legacy dimension block references=$($legacyReferences.Count)")
}

# Every active old celestial SpawnCondition needs a modern selector entry.
$legacyGenerators = Get-ChildItem -LiteralPath $legacyDimensionSourceRoot -Filter 'WorldGenerator*.java' -File -Recurse -ErrorAction SilentlyContinue
if ($legacyGenerators -and (Test-Path -LiteralPath $selection)) {
    $legacyStructureNames = [System.Collections.Generic.HashSet[string]]::new([StringComparer]::Ordinal)
    foreach ($generator in $legacyGenerators) {
        $source = Remove-JavaComments (Get-Content -LiteralPath $generator.FullName -Raw)
        foreach ($match in [regex]::Matches($source, 'registerStructure\([^\n]+?new\s+SpawnCondition\("([a-z0-9_]+)"\)')) {
            [void]$legacyStructureNames.Add($match.Groups[1].Value)
        }
    }
    $selectionSource = Get-Content -LiteralPath $selection -Raw
    foreach ($structureName in $legacyStructureNames) {
        if (-not $selectionSource.Contains('"' + $structureName + '"')) {
            $problems.Add("Legacy celestial SpawnCondition $structureName has no modern structure-selection entry.")
        }
    }
    $checks.Add("legacy celestial structures=$($legacyStructureNames.Count)")
}

# The templates are a source asset, not an approximation.  Compare every
# compressed NBT byte-for-byte, including assets that are reached only through
# jigsaw pools or a legacy WorldType path.
$legacyStructureRoot = Join-Path $legacy 'src/main/resources/assets/hbm/structures'
$modernStructureRoot = Join-Path $project 'src/main/resources/data/reinhardtshbm/structure'
if ((Test-Path -LiteralPath $legacyStructureRoot -PathType Container) -and (Test-Path -LiteralPath $modernStructureRoot -PathType Container)) {
    $legacyTemplates = @{}
    foreach ($template in Get-ChildItem -LiteralPath $legacyStructureRoot -Filter '*.nbt' -File -Recurse) {
        $key = Relative-StructurePath $legacyStructureRoot $template
        if ($legacyTemplates.ContainsKey($key)) { $problems.Add("Duplicate normalized legacy structure key: $key") }
        $legacyTemplates[$key] = $template
    }
    $modernTemplates = @{}
    foreach ($template in Get-ChildItem -LiteralPath $modernStructureRoot -Filter '*.nbt' -File -Recurse) {
        $key = Relative-StructurePath $modernStructureRoot $template
        if ($modernTemplates.ContainsKey($key)) { $problems.Add("Duplicate normalized modern structure key: $key") }
        $modernTemplates[$key] = $template
    }
    foreach ($key in $legacyTemplates.Keys) {
        if (-not $modernTemplates.ContainsKey($key)) {
            $problems.Add("Missing migrated legacy structure template: $key")
            continue
        }
        $legacyHash = Get-Sha256 $legacyTemplates[$key].FullName
        $modernHash = Get-Sha256 $modernTemplates[$key].FullName
        if ($legacyHash -ne $modernHash) {
            $problems.Add("Migrated legacy structure template differs from source bytes: $key")
        }
    }
    foreach ($key in $modernTemplates.Keys) {
        if (-not $legacyTemplates.ContainsKey($key)) {
            $problems.Add("Unreviewed modern legacy-structure template has no Space Travel source counterpart: $key")
        }
    }
    $checks.Add("structure templates legacy=$($legacyTemplates.Count), modern=$($modernTemplates.Count)")
} else {
    $problems.Add("Cannot compare legacy structure templates; source or target directory is missing.")
}

$reportPath = if ([IO.Path]::IsPathRooted($OutputReport)) { $OutputReport } else { Join-Path $project $OutputReport }
$reportDirectory = Split-Path -Parent $reportPath
if (-not (Test-Path -LiteralPath $reportDirectory)) {
    [void][IO.Directory]::CreateDirectory($reportDirectory)
}
$report = [System.Collections.Generic.List[string]]::new()
$report.Add('Legacy Space Travel dimension-port audit')
$report.Add("Legacy root: $legacy")
$report.Add("Checks: $($checks -join '; ')")
if ($problems.Count -eq 0) {
    $report.Add('Result: PASS')
} else {
    $report.Add("Result: FAIL ($($problems.Count) issue(s))")
    $problems | Sort-Object -Unique | ForEach-Object { $report.Add(" - $_") }
}
[IO.File]::WriteAllLines($reportPath, $report)

if ($problems.Count -gt 0 -and $FailOnIncomplete) {
    throw "Legacy Space Travel dimension-port audit failed:`n - " + (($problems | Sort-Object -Unique) -join "`n - ")
}
if ($problems.Count -gt 0) {
    Write-Warning "Legacy Space Travel dimension-port audit found $($problems.Count) issue(s)."
} else {
    Write-Output "Legacy Space Travel dimension-port audit passed ($($checks -join '; '))."
}
