var builder = WebApplication.CreateBuilder(args);
var app = builder.Build();
app.MapGet("/api/hello", (string? name) => new Greeting($"Hello, {name ?? "world"}"));
app.Run();
public record Greeting(string Message);