$jarPath = "target/rustpad-0.0.1-SNAPSHOT.jar"

$ports = @(8081, 8082)  

foreach ($port in $ports) {
    Write-Host "Starting node on port $port..."
    Start-Process "java" -ArgumentList "-jar `"$jarPath`" --server.port=$port"
}
