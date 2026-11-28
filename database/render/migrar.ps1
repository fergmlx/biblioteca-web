#requires -Version 7.0
param([ValidateSet('info', 'migrate')][string]$Accion = 'info')

$ErrorActionPreference = 'Stop'
$docker = (Get-Command docker.exe).Source
$secreto = Read-Host 'External Database URL de Render (la entrada permanece oculta)' -AsSecureString
$conexion = [uri]([pscredential]::new('render', $secreto).GetNetworkCredential().Password)
if ($conexion.Scheme -notin 'postgresql', 'postgres' -or !$conexion.Host.EndsWith('.render.com')) {
    throw 'Copia la External Database URL completa de Render PostgreSQL.'
}
$credenciales = $conexion.UserInfo.Split(':', 2)
if ($credenciales.Count -ne 2 -or $conexion.AbsolutePath -eq '/') {
    throw 'La URL debe incluir usuario, contraseña y base.'
}
$puerto = if ($conexion.Port -gt 0) { $conexion.Port } else { 5432 }
$raizTemporal = [IO.Path]::GetFullPath([IO.Path]::GetTempPath())
$directorio = Join-Path $raizTemporal ('biblioteca-flyway-' + [guid]::NewGuid().ToString('N'))
[void][IO.Directory]::CreateDirectory($directorio)
try {
    Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot '../db/migrations') -Filter '*.sql' -File |
        ForEach-Object { Copy-Item -LiteralPath $_.FullName -Destination $directorio }
    $v6 = Join-Path $directorio 'V6__grant_application_privileges.sql'
    $sql = [IO.File]::ReadAllText($v6)
    $anterior = 'GRANT CONNECT ON DATABASE biblioteca TO biblioteca_app;'
    $nuevo = ('DO $grant$', 'BEGIN', '    EXECUTE format(''GRANT CONNECT ON DATABASE %I TO biblioteca_app'', current_database());', 'END', '$grant$;') -join [char]10
    if (!$sql.Contains($anterior)) { throw 'Revisa la adaptación de V6 en database/render/migrate.sh.' }
    [IO.File]::WriteAllText($v6, $sql.Replace($anterior, $nuevo), [Text.UTF8Encoding]::new($false))
    $inicio = [Diagnostics.ProcessStartInfo]::new($docker)
    $inicio.UseShellExecute = $false
    $inicio.Environment['FLYWAY_URL'] = "jdbc:postgresql://$($conexion.Host):$puerto$($conexion.AbsolutePath)?sslmode=require"
    $inicio.Environment['FLYWAY_USER'] = [uri]::UnescapeDataString($credenciales[0])
    $inicio.Environment['FLYWAY_PASSWORD'] = [uri]::UnescapeDataString($credenciales[1])
    foreach ($arg in 'run','--rm','--env','FLYWAY_URL','--env','FLYWAY_USER','--env','FLYWAY_PASSWORD','--volume',"${directorio}:/flyway/sql:ro",'flyway/flyway:11.7.2',$Accion) {
        [void]$inicio.ArgumentList.Add($arg)
    }
    $proceso = [Diagnostics.Process]::Start($inicio)
    $proceso.WaitForExit()
    if ($proceso.ExitCode -ne 0) { throw "Flyway terminó con código $($proceso.ExitCode)." }
} finally {
    if ([IO.Path]::GetDirectoryName([IO.Path]::GetFullPath($directorio)).TrimEnd('\') -eq $raizTemporal.TrimEnd('\')) {
        Get-ChildItem -LiteralPath $directorio -File -Filter '*.sql' |
            ForEach-Object { Remove-Item -LiteralPath $_.FullName }
        Remove-Item -LiteralPath $directorio
    }
}
