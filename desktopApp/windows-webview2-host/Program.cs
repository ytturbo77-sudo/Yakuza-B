using System;
using System.Collections.Concurrent;
using System.IO;
using System.Text.Json;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace YakuzaB.WebView2Host;

/// <summary>
/// Companion native Windows host backed by Microsoft Edge WebView2 Runtime.
/// Communicates with the Compose Desktop shell over stdio JSON-lines IPC.
/// Enforces:
/// - Isolated InPrivate CoreWebView2Environment user-data directory for private tabs
/// - Strict TLS certificate error blocking (no automatic bypass)
/// - Tracker request filtering via WebResourceRequested
/// - Popup blocking
/// </summary>
internal static class Program
{
    private static readonly string[] BlockedHosts =
    [
        "doubleclick.net", "googlesyndication.com", "googleadservices.com",
        "google-analytics.com", "googletagmanager.com", "connect.facebook.net",
        "ads.twitter.com", "analytics.tiktok.com", "taboola.com", "outbrain.com",
        "criteo.com", "scorecardresearch.com", "mixpanel.com", "hotjar.com",
    ];

    private static bool _adBlockEnabled = true;
    private static bool _blockThirdPartyCookies = true;
    private static readonly ConcurrentDictionary<string, WebView2> Views = new();
    private static readonly ConcurrentDictionary<string, bool> DesktopUserAgentModes = new();
    private static readonly ConcurrentDictionary<string, string> DefaultUserAgents = new();
    private static Form? _hostForm;
    private static string? _privateTempDir;

    [STAThread]
    private static void Main()
    {
        ApplicationConfiguration.Initialize();
        _hostForm = new Form { Text = "Yakuza B WebView2 Engine", Width = 1024, Height = 700, Visible = false };
        _ = Task.Run(ListenLoopAsync);
        Application.Run(_hostForm);
    }

    private static async Task ListenLoopAsync()
    {
        string? line;
        while ((line = await Console.In.ReadLineAsync()) != null)
        {
            if (string.IsNullOrWhiteSpace(line)) continue;
            try
            {
                using var doc = JsonDocument.Parse(line);
                var root = doc.RootElement;
                var cmd = root.GetProperty("cmd").GetString() ?? "";
                if (cmd == "shutdown")
                {
                    CleanupPrivateDir();
                    _hostForm?.Invoke(() => _hostForm.Close());
                    break;
                }
                if (cmd == "clear_private")
                {
                    CleanupPrivateDir();
                    continue;
                }
                if (cmd == "load")
                {
                    var tabId = root.GetProperty("tabId").GetString() ?? "";
                    var url = root.GetProperty("url").GetString() ?? "";
                    var isPrivate = root.TryGetProperty("private", out var p) && p.GetBoolean();
                    if (!url.StartsWith("https://", StringComparison.OrdinalIgnoreCase) &&
                        !url.StartsWith("http://", StringComparison.OrdinalIgnoreCase))
                        continue;
                    _hostForm?.Invoke(async () => await EnsureAndLoadAsync(tabId, url, isPrivate));
                }
                else if (cmd == "back" && root.TryGetProperty("tabId", out var backId))
                {
                    if (Views.TryGetValue(backId.GetString() ?? "", out var v))
                        _hostForm?.Invoke(() => { if (v.CoreWebView2?.CanGoBack == true) v.CoreWebView2.GoBack(); });
                }
                else if (cmd == "forward" && root.TryGetProperty("tabId", out var fwdId))
                {
                    if (Views.TryGetValue(fwdId.GetString() ?? "", out var v))
                        _hostForm?.Invoke(() => { if (v.CoreWebView2?.CanGoForward == true) v.CoreWebView2.GoForward(); });
                }
                else if (cmd == "reload" && root.TryGetProperty("tabId", out var rId))
                {
                    if (Views.TryGetValue(rId.GetString() ?? "", out var v))
                        _hostForm?.Invoke(() => v.CoreWebView2?.Reload());
                }
                else if (cmd == "close" && root.TryGetProperty("tabId", out var cId))
                {
                    var tabId = cId.GetString() ?? "";
                    DesktopUserAgentModes.TryRemove(tabId, out _);
                    DefaultUserAgents.TryRemove(tabId, out _);
                    if (Views.TryRemove(tabId, out var v))
                        _hostForm?.Invoke(() => { v.Dispose(); });
                }
                else if (cmd == "stop" && root.TryGetProperty("tabId", out var sId))
                {
                    if (Views.TryGetValue(sId.GetString() ?? "", out var v))
                        _hostForm?.Invoke(() => v.CoreWebView2?.Stop());
                }
                else if (cmd == "ua" &&
                         root.TryGetProperty("tabId", out var uaId) &&
                         root.TryGetProperty("desktop", out var desktop))
                {
                    var tabId = uaId.GetString() ?? "";
                    var desktopMode = desktop.GetBoolean();
                    DesktopUserAgentModes[tabId] = desktopMode;
                    _hostForm?.Invoke(() =>
                    {
                        if (Views.TryGetValue(tabId, out var v) && v.CoreWebView2 is { } core)
                            ApplyUserAgentMode(tabId, core, desktopMode);
                    });
                }
                else if (cmd == "find" &&
                         root.TryGetProperty("tabId", out var findId) &&
                         root.TryGetProperty("query", out var query) &&
                         root.TryGetProperty("forward", out var forward))
                {
                    var tabId = findId.GetString() ?? "";
                    _hostForm?.Invoke(() =>
                    {
                        if (Views.TryGetValue(tabId, out var v) && v.CoreWebView2 is { } core)
                        {
                            var searchText = query.GetString() ?? "";
                            var backwards = !forward.GetBoolean();
                            var script = searchText.Length == 0
                                ? "window.getSelection()?.removeAllRanges();"
                                : $"window.find({JsonSerializer.Serialize(searchText)}, false, {backwards.ToString().ToLowerInvariant()});";
                            _ = core.ExecuteScriptAsync(script);
                        }
                    });
                }
                else if (cmd == "set_adblock" && root.TryGetProperty("enabled", out var ab))
                {
                    _adBlockEnabled = ab.GetBoolean();
                }
                else if (cmd == "cookie_policy" && root.TryGetProperty("blockThirdParty", out var blockThirdParty))
                {
                    _blockThirdPartyCookies = blockThirdParty.GetBoolean();
                    _hostForm?.Invoke(() =>
                    {
                        foreach (var view in Views.Values)
                        {
                            if (view.CoreWebView2 is { } core)
                                ApplyCookiePolicy(core);
                        }
                    });
                }
                else if (cmd == "clear_all")
                {
                    CleanupPrivateDir();
                    _hostForm?.Invoke(async () =>
                    {
                        foreach (var v in Views.Values)
                        {
                            try
                            {
                                await v.CoreWebView2.Profile.ClearBrowsingDataAsync();
                            }
                            catch { }
                        }
                    });
                }
            }
            catch (Exception ex)
            {
                EmitEvent("error", $"{ex.GetType().Name}");
            }
        }
    }

    private static async Task EnsureAndLoadAsync(string tabId, string url, bool isPrivate)
    {
        if (!Views.TryGetValue(tabId, out var view))
        {
            view = new WebView2 { Dock = DockStyle.Fill };
            string userDataDir = isPrivate
                ? (_privateTempDir ??= Path.Combine(Path.GetTempPath(), $"yakuzab-private-{Guid.NewGuid():N}"))
                : Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "YakuzaB", "WebView2");
            Directory.CreateDirectory(userDataDir);

            var env = await CoreWebView2Environment.CreateAsync(userDataFolder: userDataDir);
            var options = env.CreateCoreWebView2ControllerOptions();
            options.IsInPrivateModeEnabled = isPrivate;
            await view.EnsureCoreWebView2Async(env, options);

            var core = view.CoreWebView2;
            DefaultUserAgents[tabId] = core.Settings.UserAgent;
            if (DesktopUserAgentModes.TryGetValue(tabId, out var desktopMode))
                ApplyUserAgentMode(tabId, core, desktopMode);
            ApplyCookiePolicy(core);
            core.AddWebResourceRequestedFilter("*", CoreWebView2WebResourceContext.All);
            core.WebResourceRequested += (_, e) =>
            {
                if (!_adBlockEnabled) return;
                if (Uri.TryCreate(e.Request.Uri, UriKind.Absolute, out var uri))
                {
                    var host = uri.Host.ToLowerInvariant().TrimEnd('.');
                    foreach (var blocked in BlockedHosts)
                    {
                        if (host == blocked || host.EndsWith("." + blocked))
                        {
                            e.Response = env.CreateWebResourceResponse(Stream.Null, 204, "Blocked", "Content-Type: text/plain");
                            return;
                        }
                    }
                }
            };
            core.ServerCertificateErrorDetected += (_, e) =>
            {
                // Strictly cancel invalid TLS certificates — never bypass!
                e.Action = CoreWebView2ServerCertificateErrorAction.Cancel;
                EmitJson(new { @event = "ssl_blocked", url = e.RequestUri, reason = e.ErrorStatus.ToString() });
            };
            core.NewWindowRequested += (_, e) =>
            {
                e.Handled = true;
                EmitJson(new { @event = "popup_blocked", host = Uri.TryCreate(e.Uri, UriKind.Absolute, out var u) ? u.Host : "popup" });
            };
            core.NavigationCompleted += (_, _) =>
            {
                EmitJson(new
                {
                    @event = "nav",
                    tabId,
                    url = core.Source,
                    title = core.DocumentTitle,
                    canGoBack = core.CanGoBack,
                    canGoForward = core.CanGoForward,
                });
            };
            Views[tabId] = view;
            _hostForm?.Controls.Add(view);
            _hostForm?.Show();
        }
        view.CoreWebView2.Navigate(url);
    }

    private static void ApplyUserAgentMode(string tabId, CoreWebView2 core, bool desktopMode)
    {
        core.Settings.UserAgent = desktopMode
            ? DefaultUserAgents.GetValueOrDefault(tabId) ?? core.Settings.UserAgent
            : "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36";
    }

    private static void ApplyCookiePolicy(CoreWebView2 core)
    {
        core.Profile.PreferredTrackingPreventionLevel = _blockThirdPartyCookies
            ? CoreWebView2TrackingPreventionLevel.Strict
            : CoreWebView2TrackingPreventionLevel.Balanced;
    }

    private static void CleanupPrivateDir()
    {
        if (_privateTempDir != null && Directory.Exists(_privateTempDir))
        {
            try { Directory.Delete(_privateTempDir, recursive: true); } catch { }
            _privateTempDir = null;
        }
    }

    private static void EmitEvent(string name, string message) =>
        EmitJson(new { @event = name, message });

    private static void EmitJson(object payload) =>
        Console.Out.WriteLine(JsonSerializer.Serialize(payload));
}
