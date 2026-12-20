# Run in an elevated PowerShell session to read the Windows Security log.
# This exports events without changing the Security log.
param([string]$OutputPath = ".\security-export.csv")

$ErrorActionPreference = "Stop"
Get-WinEvent -FilterHashtable @{ LogName = "Security"; Id = 4624, 4625, 4720 } |
    Select-Object @{Name="TimeCreated"; Expression={$_.TimeCreated.ToUniversalTime().ToString('o')}},
        Id, ProviderName, MachineName, Message |
    Export-Csv -LiteralPath $OutputPath -NoTypeInformation -Encoding UTF8
