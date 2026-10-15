$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$resourceRoot = Join-Path $projectRoot 'src/main/resources'

$boxVariants = @(
    'fluid_duct_box_copper',
    'fluid_duct_box_white',
    'fluid_duct_box_silver_size_1',
    'fluid_duct_box_copper_size_1',
    'fluid_duct_box_white_size_1',
    'fluid_duct_box_silver_size_2',
    'fluid_duct_box_copper_size_2',
    'fluid_duct_box_white_size_2',
    'fluid_duct_box_silver_size_3',
    'fluid_duct_box_copper_size_3',
    'fluid_duct_box_white_size_3',
    'fluid_duct_box_silver_size_4',
    'fluid_duct_box_copper_size_4',
    'fluid_duct_box_white_size_4'
)
$exhaustVariants = @(
    'fluid_duct_exhaust_size_1',
    'fluid_duct_exhaust_size_2',
    'fluid_duct_exhaust_size_3',
    'fluid_duct_exhaust_size_4'
)

function Write-Utf8NoBom([string] $path, [string] $content) {
    $directory = Split-Path -Parent $path
    New-Item -ItemType Directory -Force -Path $directory | Out-Null
    [System.IO.File]::WriteAllText($path, $content + "`n", [System.Text.UTF8Encoding]::new($false))
}

function Write-Variant([string] $id, [string] $parent) {
    $blockstate = @"
{
  "multipart": [
    { "apply": { "model": "reinhardtshbm:block/$parent" } }
  ]
}
"@
    $itemModel = @"
{
  "parent": "reinhardtshbm:block/$parent"
}
"@
    $lootTable = @"
{
  "type": "minecraft:block",
  "pools": [
    {
      "rolls": 1,
      "conditions": [
        { "condition": "minecraft:survives_explosion" }
      ],
      "entries": [
        { "type": "minecraft:item", "name": "reinhardtshbm:$id" }
      ]
    }
  ]
}
"@
    Write-Utf8NoBom (Join-Path $resourceRoot "assets/reinhardtshbm/blockstates/$id.json") $blockstate
    Write-Utf8NoBom (Join-Path $resourceRoot "assets/reinhardtshbm/models/item/$id.json") $itemModel
    Write-Utf8NoBom (Join-Path $resourceRoot "data/reinhardtshbm/loot_table/blocks/$id.json") $lootTable
}

foreach ($id in $boxVariants) {
    Write-Variant $id 'fluid_duct_box'
}
foreach ($id in $exhaustVariants) {
    Write-Variant $id 'fluid_duct_exhaust'
}

$legacyTextureRoot = 'E:/MC/Modsource/HBM_1.7.10新/src/main/resources/assets/hbm/textures/blocks'
$targetTextureRoot = Join-Path $resourceRoot 'assets/reinhardtshbm/textures/block'
foreach ($material in @('copper', 'white')) {
    Get-ChildItem -LiteralPath $legacyTextureRoot -Filter "boxduct_${material}_*.png" | ForEach-Object {
        Copy-Item -LiteralPath $_.FullName -Destination (Join-Path $targetTextureRoot $_.Name) -Force
    }
}

Write-Host "Generated $($boxVariants.Count + $exhaustVariants.Count) flattened duct resource sets and copied legacy copper/white textures."
