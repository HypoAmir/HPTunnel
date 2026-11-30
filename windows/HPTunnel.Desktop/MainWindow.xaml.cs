using HPTunnel.Desktop.Models;
using HPTunnel.Desktop.Services;
using Microsoft.UI;
using Microsoft.UI.Xaml;
using Microsoft.UI.Xaml.Controls;
using Microsoft.UI.Xaml.Media;
using Microsoft.UI.Xaml.Shapes;
using System.Collections.ObjectModel;
using Windows.Storage.Pickers;
using Windows.UI;
using WinRT.Interop;

namespace HPTunnel.Desktop;

public sealed partial class MainWindow : Window
{
    private static readonly Color Bg = Color.FromArgb(255, 8, 15, 26);
    private static readonly Color GlassTop = Color.FromArgb(230, 30, 51, 72);
    private static readonly Color GlassBottom = Color.FromArgb(220, 20, 34, 52);
    private static readonly Color Edge = Color.FromArgb(75, 169, 215, 245);
    private static readonly Color Ice = Color.FromArgb(255, 169, 215, 245);
    private static readonly Color Muted = Color.FromArgb(255, 159, 179, 200);
    private static readonly Color White = Color.FromArgb(255, 234, 244, 255);
    private readonly ProfileStore _store = new();
    private readonly ObservableCollection<ServerProfile> _profiles = [];
    private readonly StackPanel _pageHost = new() { Spacing = 18 };
    private TextBlock _pageTitle = new();
    private TextBlock _pageSubtitle = new();
    private TextBox? _importBox;
    private bool _fa = true;
    private string _page = "home";

    public MainWindow()
    {
        InitializeComponent();
        Title = "HPTunnel";
        SystemBackdrop = new MicaBackdrop();
        BuildShell();
        _ = LoadProfilesAsync();
        ShowPage("home");
    }

    private async Task LoadProfilesAsync()
    {
        foreach (var profile in await _store.LoadAsync()) _profiles.Add(profile);
        if (_page == "home") ShowPage("home");
    }

    private void BuildShell()
    {
        var root = new Grid { Background = B(Bg) };
        root.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(238) });
        root.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });

        var railBorder = new Border { Background = B(Color.FromArgb(180, 10, 22, 36)), Padding = new Thickness(18, 22, 18, 18) };
        var rail = new Grid();
        rail.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        rail.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
        rail.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        var brand = new StackPanel { Spacing = 4, Margin = new Thickness(4, 4, 4, 28) };
        brand.Children.Add(new TextBlock { Text = "HP", FontSize = 13, FontWeight = Microsoft.UI.Text.FontWeights.Bold, Foreground = B(Ice) });
        brand.Children.Add(new TextBlock { Text = "HPTunnel", FontSize = 25, FontWeight = Microsoft.UI.Text.FontWeights.Bold, Foreground = B(White) });
        brand.Children.Add(new TextBlock { Text = "YOUR CONNECTION, YOUR CONTROL", FontSize = 9, CharacterSpacing = 130, Foreground = B(Muted) });
        rail.Children.Add(brand);

        var nav = new StackPanel { Spacing = 8 };
        nav.Children.Add(NavButton("⌂", "خانه", "Home", "home"));
        nav.Children.Add(NavButton("◈", "سرورها", "Servers", "servers"));
        nav.Children.Add(NavButton("＋", "افزودن کانفیگ", "Import", "import"));
        nav.Children.Add(NavButton("⚙", "تنظیمات", "Settings", "settings"));
        Grid.SetRow(nav, 1); rail.Children.Add(nav);

        var footer = new StackPanel { Spacing = 8, VerticalAlignment = VerticalAlignment.Bottom };
        footer.Children.Add(new Border { Height = 1, Background = B(Edge), Margin = new Thickness(0, 0, 0, 8) });
        footer.Children.Add(new TextBlock { Text = "HPTUNNEL  •  DESKTOP PREVIEW", FontSize = 9, Foreground = B(Muted), TextWrapping = TextWrapping.Wrap });
        var lang = new Button { Content = "فارسی  /  EN", HorizontalAlignment = HorizontalAlignment.Stretch, Background = B(GlassBottom), Foreground = B(White), BorderBrush = B(Edge), BorderThickness = new Thickness(1), CornerRadius = new CornerRadius(12), Padding = new Thickness(10, 8, 10, 8) };
        lang.Click += (_, _) => { _fa = !_fa; ShowPage(_page); };
        footer.Children.Add(lang); Grid.SetRow(footer, 2); rail.Children.Add(footer);
        railBorder.Child = rail;

        var mainBorder = new Border { Padding = new Thickness(30, 22, 30, 28) };
        var main = new Grid { RowSpacing = 20 };
        main.RowDefinitions.Add(new RowDefinition { Height = GridLength.Auto });
        main.RowDefinitions.Add(new RowDefinition { Height = new GridLength(1, GridUnitType.Star) });
        var header = new Grid();
        header.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
        header.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        var heading = new StackPanel { Spacing = 3 };
        _pageTitle = new TextBlock { Text = "خانه", FontSize = 25, FontWeight = Microsoft.UI.Text.FontWeights.SemiBold, Foreground = B(White) };
        _pageSubtitle = new TextBlock { Text = "مدیریت اتصال و پروفایل‌ها", FontSize = 12, Foreground = B(Muted) };
        heading.Children.Add(_pageTitle); heading.Children.Add(_pageSubtitle); header.Children.Add(heading);
        var status = new Border { Background = B(GlassBottom), BorderBrush = B(Edge), BorderThickness = new Thickness(1), CornerRadius = new CornerRadius(16), Padding = new Thickness(13, 8, 13, 8), VerticalAlignment = VerticalAlignment.Center };
        status.Child = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 8, Children = {
            new Ellipse { Width = 7, Height = 7, Fill = B(Color.FromArgb(255, 255, 190, 100)), VerticalAlignment = VerticalAlignment.Center },
            new TextBlock { Text = _fa ? "پیش‌نمایش دسکتاپ" : "DESKTOP PREVIEW", FontSize = 11, Foreground = B(Muted) }
        }};
        Grid.SetColumn(status, 1); header.Children.Add(status); main.Children.Add(header);
        var scroll = new ScrollViewer { VerticalScrollBarVisibility = ScrollBarVisibility.Auto, HorizontalScrollBarVisibility = ScrollBarVisibility.Disabled, Content = _pageHost };
        Grid.SetRow(scroll, 1); main.Children.Add(scroll);
        mainBorder.Child = main;
        Grid.SetColumn(railBorder, 0); Grid.SetColumn(mainBorder, 1);
        root.Children.Add(railBorder); root.Children.Add(mainBorder);
        Content = root;
    }

    private Button NavButton(string glyph, string fa, string en, string page)
    {
        var button = new Button { HorizontalContentAlignment = HorizontalAlignment.Stretch, Background = B(Colors.Transparent), BorderThickness = new Thickness(0), Padding = new Thickness(12), CornerRadius = new CornerRadius(13) };
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 13 };
        row.Children.Add(new TextBlock { Text = glyph, FontSize = 18, Width = 24, Foreground = B(Ice), VerticalAlignment = VerticalAlignment.Center });
        row.Children.Add(new TextBlock { Text = _fa ? fa : en, FontSize = 13, Foreground = B(White), VerticalAlignment = VerticalAlignment.Center });
        button.Content = row; button.Click += (_, _) => ShowPage(page); return button;
    }

    private void ShowPage(string page)
    {
        _page = page; _pageHost.Children.Clear();
        _pageHost.FlowDirection = _fa ? FlowDirection.RightToLeft : FlowDirection.LeftToRight;
        _pageTitle.Text = page switch { "home" => T("خانه", "Home"), "servers" => T("سرورها", "Servers"), "import" => T("افزودن کانفیگ", "Import configuration"), _ => T("تنظیمات", "Settings") };
        _pageSubtitle.Text = page switch { "home" => T("اتصال، وضعیت و میانبرهای شما", "Your connection, status and shortcuts"), "servers" => T("پروفایل‌های ذخیره‌شده روی این دستگاه", "Profiles saved on this device"), "import" => T("کانفیگ یا لینک اشتراک خود را اضافه کنید", "Add a configuration or subscription link"), _ => T("شخصی‌سازی تجربه HPTunnel", "Personalize your HPTunnel experience") };
        if (page == "home") BuildHome(); else if (page == "servers") BuildServers(); else if (page == "import") BuildImport(); else BuildSettings();
    }

    private void BuildHome()
    {
        var hero = new Border { Background = new LinearGradientBrush { StartPoint = new Windows.Foundation.Point(0, 0), EndPoint = new Windows.Foundation.Point(1, 1), GradientStops = {
            new GradientStop { Color = Color.FromArgb(255, 35, 75, 105), Offset = 0 }, new GradientStop { Color = Color.FromArgb(255, 19, 35, 54), Offset = 1 } } },
            BorderBrush = B(Color.FromArgb(100, 190, 225, 250)), BorderThickness = new Thickness(1), CornerRadius = new CornerRadius(26), Padding = new Thickness(28) };
        var hs = new StackPanel { Spacing = 16 };
        hs.Children.Add(new TextBlock { Text = T("اتصال شما، کنترل شما", "YOUR CONNECTION, YOUR CONTROL"), FontSize = 11, CharacterSpacing = 160, Foreground = B(Ice) });
        hs.Children.Add(new TextBlock { Text = T("آماده‌ی شروع هستید؟", "Ready when you are."), FontSize = 30, FontWeight = Microsoft.UI.Text.FontWeights.SemiBold, Foreground = B(White) });
        hs.Children.Add(new TextBlock { Text = T("پروفایل موردنظر را انتخاب و مدیریت کنید. موتور اتصال ویندوز در حال توسعه است.", "Choose and manage a profile. The Windows tunnel engine is still under development."), FontSize = 13, Foreground = B(Muted), TextWrapping = TextWrapping.Wrap, MaxWidth = 650 });
        var actions = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10 };
        var add = ActionButton(T("افزودن کانفیگ", "Add configuration"), true); add.Click += (_, _) => ShowPage("import");
        var servers = ActionButton(T("مشاهده سرورها", "View servers"), false); servers.Click += (_, _) => ShowPage("servers");
        actions.Children.Add(add); actions.Children.Add(servers); hs.Children.Add(actions); hero.Child = hs; _pageHost.Children.Add(hero);

        var stats = new Grid { ColumnSpacing = 14 };
        for (var i = 0; i < 3; i++) stats.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
        AddStat(stats, 0, "◈", _profiles.Count.ToString(), T("پروفایل ذخیره‌شده", "Saved profiles"));
        AddStat(stats, 1, "⇅", "—", T("ترافیک مصرفی", "Traffic used"));
        AddStat(stats, 2, "◉", "OFF", T("وضعیت تونل", "Tunnel status"));
        _pageHost.Children.Add(stats);
        _pageHost.Children.Add(SectionTitle(T("وضعیت اتصال", "Connection status"), T("اتصال واقعی تا زمان اضافه‌شدن موتور VPN غیرفعال است.", "Live VPN is unavailable until the tunnel engine is integrated.")));
        var warning = Card();
        warning.Child = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 12, Children = {
            new TextBlock { Text = "ⓘ", FontSize = 22, Foreground = B(Color.FromArgb(255, 255, 195, 115)), VerticalAlignment = VerticalAlignment.Center },
            new StackPanel { Spacing = 4, Children = {
                new TextBlock { Text = T("موتور اتصال هنوز متصل نشده", "Tunnel engine not connected"), FontSize = 14, FontWeight = Microsoft.UI.Text.FontWeights.SemiBold, Foreground = B(White) },
                new TextBlock { Text = T("این نسخه فعلاً برای مدیریت و واردکردن پروفایل‌هاست؛ وضعیت اتصال ساختگی نمایش داده نمی‌شود.", "This preview manages and imports profiles. It will never display a fake connected state."), FontSize = 12, Foreground = B(Muted), TextWrapping = TextWrapping.Wrap }
            }}
        }};
        _pageHost.Children.Add(warning);
        _pageHost.Children.Add(SectionTitle(T("آخرین پروفایل‌ها", "Recent profiles"), T("پروفایل‌ها به‌صورت محلی ذخیره می‌شوند.", "Profiles are stored locally.")));
        if (_profiles.Count == 0) _pageHost.Children.Add(EmptyState(T("هنوز پروفایلی اضافه نکرده‌اید", "No profiles added yet"), T("از بخش افزودن کانفیگ شروع کنید.", "Start from the Import section.")));
        else foreach (var profile in _profiles.Take(3)) _pageHost.Children.Add(ProfileCard(profile));
    }

    private void BuildServers()
    {
        var header = new Grid(); header.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) }); header.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        header.Children.Add(SectionTitle(T("کتابخانه سرورها", "Server library"), T("اطلاعات پروفایل‌ها روی همین دستگاه نگهداری می‌شود.", "Your profiles stay on this device.")));
        var add = ActionButton(T("＋ افزودن", "＋ Add"), true); add.Click += (_, _) => ShowPage("import"); Grid.SetColumn(add, 1); header.Children.Add(add); _pageHost.Children.Add(header);
        if (_profiles.Count == 0) { _pageHost.Children.Add(EmptyState(T("لیست سرورها خالی است", "Your server list is empty"), T("لینک VLESS، VMess، Trojan، Shadowsocks یا فایل WireGuard وارد کنید.", "Import a VLESS, VMess, Trojan, Shadowsocks link or a WireGuard file."))); return; }
        foreach (var profile in _profiles) _pageHost.Children.Add(ProfileCard(profile, true));
    }

    private void BuildImport()
    {
        _pageHost.Children.Add(SectionTitle(T("افزودن پروفایل جدید", "Add a new profile"), T("لینک‌ها یا متن کانفیگ را وارد کنید.", "Paste a link or configuration text.")));
        var card = Card(); var stack = new StackPanel { Spacing = 12 };
        stack.Children.Add(new TextBlock { Text = T("لینک یا کانفیگ", "Link or configuration"), FontSize = 13, Foreground = B(White), FontWeight = Microsoft.UI.Text.FontWeights.SemiBold });
        _importBox = new TextBox { AcceptsReturn = true, MinHeight = 170, PlaceholderText = "vless://…\nvmess://…\ntrojan://…\nss://…\n[Interface]\n…", TextWrapping = TextWrapping.Wrap, Background = B(Color.FromArgb(150, 8, 18, 30)), Foreground = B(White), BorderBrush = B(Edge), CornerRadius = new CornerRadius(13), Padding = new Thickness(14) };
        stack.Children.Add(_importBox);
        var row = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 10 };
        var paste = ActionButton(T("چسباندن از کلیپ‌بورد", "Paste from clipboard"), false);
        paste.Click += async (_, _) => { var data = Windows.ApplicationModel.DataTransfer.Clipboard.GetContent(); if (data.Contains(Windows.ApplicationModel.DataTransfer.StandardDataFormats.Text)) _importBox.Text = await data.GetTextAsync(); };
        var file = ActionButton(T("انتخاب فایل", "Choose file"), false); file.Click += async (_, _) => await ImportFileAsync();
        var save = ActionButton(T("ذخیره پروفایل‌ها", "Save profiles"), true); save.Click += async (_, _) => await ImportTextAsync();
        row.Children.Add(paste); row.Children.Add(file); row.Children.Add(save); stack.Children.Add(row);
        stack.Children.Add(new TextBlock { Text = T("فرمت‌های اولیه: VLESS، VMess، Trojan، Shadowsocks و WireGuard. برای امنیت، کلیدها و لینک‌های خصوصی را با دیگران به اشتراک نگذارید.", "Initial formats: VLESS, VMess, Trojan, Shadowsocks and WireGuard. Keep private keys and subscription URLs confidential."), FontSize = 11, Foreground = B(Muted), TextWrapping = TextWrapping.Wrap });
        card.Child = stack; _pageHost.Children.Add(card);
    }

    private async Task ImportTextAsync()
    {
        if (_importBox is null || string.IsNullOrWhiteSpace(_importBox.Text)) { await MessageAsync(T("متنی وارد نشده است.", "Nothing to import.")); return; }
        var parsed = ProfileParser.ParseText(_importBox.Text);
        if (parsed.Count == 0) { await MessageAsync(T("کانفیگ قابل‌شناسایی پیدا نشد. لینک‌های پشتیبانی‌شده یا فایل WireGuard وارد کنید.", "No supported configuration was detected.")); return; }
        foreach (var profile in parsed) _profiles.Insert(0, profile);
        await _store.SaveAsync(_profiles); _importBox.Text = "";
        await MessageAsync(T($"{parsed.Count} پروفایل اضافه شد.", $"{parsed.Count} profile(s) imported."));
        ShowPage("servers");
    }

    private async Task ImportFileAsync()
    {
        var picker = new FileOpenPicker();
        picker.FileTypeFilter.Add(".conf"); picker.FileTypeFilter.Add(".txt"); picker.FileTypeFilter.Add(".json");
        InitializeWithWindow.Initialize(picker, WindowNative.GetWindowHandle(this));
        var file = await picker.PickSingleFileAsync();
        if (file is null) return;
        var text = await Windows.Storage.FileIO.ReadTextAsync(file);
        if (_importBox is not null) { _importBox.Text = text; await ImportTextAsync(); }
    }

    private void BuildSettings()
    {
        _pageHost.Children.Add(SectionTitle(T("ظاهر و زبان", "Appearance & language"), T("هویت بصری نسخه اندروید در این نسخه دسکتاپ ادامه پیدا می‌کند.", "The Android visual identity carries over to desktop.")));
        var language = Card(); var ls = new StackPanel { Spacing = 12 };
        ls.Children.Add(new TextBlock { Text = T("زبان رابط کاربری", "Interface language"), FontSize = 14, Foreground = B(White), FontWeight = Microsoft.UI.Text.FontWeights.SemiBold });
        var toggle = ActionButton(_fa ? "فارسی  ✓     English" : "فارسی     English  ✓", false); toggle.Click += (_, _) => { _fa = !_fa; ShowPage("settings"); };
        ls.Children.Add(toggle); language.Child = ls; _pageHost.Children.Add(language);
        var theme = Card(); theme.Child = new StackPanel { Spacing = 12, Children = {
            new TextBlock { Text = T("پالت رنگی", "Accent palette"), FontSize = 14, Foreground = B(White), FontWeight = Microsoft.UI.Text.FontWeights.SemiBold },
            new TextBlock { Text = T("آبی یخی، شیشه مات و پس‌زمینه سرمه‌ای مطابق نسخه اندروید.", "Ice blue, frosted glass and deep navy inspired by Android."), FontSize = 12, Foreground = B(Muted), TextWrapping = TextWrapping.Wrap }
        }}; _pageHost.Children.Add(theme);
        _pageHost.Children.Add(SectionTitle(T("درباره برنامه", "About"), "HPTunnel • Windows Desktop"));
        var about = Card(); about.Child = new StackPanel { Spacing = 6, Children = {
            new TextBlock { Text = "HPTunnel for Windows", FontSize = 15, Foreground = B(White), FontWeight = Microsoft.UI.Text.FontWeights.SemiBold },
            new TextBlock { Text = "Developed by HypoAmir", FontSize = 12, Foreground = B(Muted) },
            new TextBlock { Text = T("پیش‌نمایش توسعه؛ موتور VPN هنوز در دست پیاده‌سازی است.", "Development preview; the VPN engine is not implemented yet."), FontSize = 11, Foreground = B(Muted) }
        }}; _pageHost.Children.Add(about);
    }

    private Border ProfileCard(ServerProfile profile, bool allowDelete = false)
    {
        var card = Card(); var grid = new Grid();
        grid.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) }); grid.ColumnDefinitions.Add(new ColumnDefinition { Width = GridLength.Auto });
        var info = new StackPanel { Spacing = 5 };
        info.Children.Add(new TextBlock { Text = profile.Name, FontSize = 14, Foreground = B(White), FontWeight = Microsoft.UI.Text.FontWeights.SemiBold });
        info.Children.Add(new TextBlock { Text = $"{profile.Protocol}   •   {profile.Address}{(profile.Port is null ? "" : ":" + profile.Port)}", FontSize = 11, Foreground = B(Muted) });
        grid.Children.Add(info);
        var actions = new StackPanel { Orientation = Orientation.Horizontal, Spacing = 6, VerticalAlignment = VerticalAlignment.Center };
        var copy = ActionButton(T("کپی", "Copy"), false);
        copy.Click += async (_, _) => { var dp = new Windows.ApplicationModel.DataTransfer.DataPackage(); dp.SetText(profile.RawConfiguration); Windows.ApplicationModel.DataTransfer.Clipboard.SetContent(dp); await MessageAsync(T("کانفیگ کپی شد.", "Configuration copied.")); };
        actions.Children.Add(copy);
        if (allowDelete) { var del = ActionButton(T("حذف", "Delete"), false); del.Click += async (_, _) => { _profiles.Remove(profile); await _store.SaveAsync(_profiles); ShowPage("servers"); }; actions.Children.Add(del); }
        Grid.SetColumn(actions, 1); grid.Children.Add(actions); card.Child = grid; return card;
    }

    private void AddStat(Grid grid, int column, string glyph, string value, string label)
    {
        var card = Card(); card.Child = new StackPanel { Spacing = 7, Children = {
            new TextBlock { Text = glyph, FontSize = 17, Foreground = B(Ice) },
            new TextBlock { Text = value, FontSize = 23, FontWeight = Microsoft.UI.Text.FontWeights.SemiBold, Foreground = B(White) },
            new TextBlock { Text = label, FontSize = 11, Foreground = B(Muted) }
        }};
        Grid.SetColumn(card, column); grid.Children.Add(card);
    }

    private Border EmptyState(string title, string description)
    {
        var card = Card(); card.Padding = new Thickness(24);
        card.Child = new StackPanel { Spacing = 8, HorizontalAlignment = HorizontalAlignment.Center, Children = {
            new TextBlock { Text = "◈", FontSize = 26, Foreground = B(Ice), HorizontalAlignment = HorizontalAlignment.Center },
            new TextBlock { Text = title, FontSize = 14, Foreground = B(White), FontWeight = Microsoft.UI.Text.FontWeights.SemiBold, HorizontalAlignment = HorizontalAlignment.Center },
            new TextBlock { Text = description, FontSize = 12, Foreground = B(Muted), TextWrapping = TextWrapping.Wrap, TextAlignment = TextAlignment.Center }
        }}; return card;
    }

    private UIElement SectionTitle(string title, string subtitle) => new StackPanel { Spacing = 4, Children = {
        new TextBlock { Text = title, FontSize = 16, Foreground = B(White), FontWeight = Microsoft.UI.Text.FontWeights.SemiBold },
        new TextBlock { Text = subtitle, FontSize = 11, Foreground = B(Muted), TextWrapping = TextWrapping.Wrap }
    }};

    private Border Card() => new()
    {
        Background = new LinearGradientBrush { StartPoint = new Windows.Foundation.Point(0, 0), EndPoint = new Windows.Foundation.Point(0, 1), GradientStops = {
            new GradientStop { Color = GlassTop, Offset = 0 }, new GradientStop { Color = GlassBottom, Offset = 1 } } },
        BorderBrush = B(Edge), BorderThickness = new Thickness(1), CornerRadius = new CornerRadius(20), Padding = new Thickness(20)
    };

    private Button ActionButton(string label, bool primary) => new()
    {
        Content = label, Padding = new Thickness(17, 10, 17, 10), CornerRadius = new CornerRadius(12),
        Background = B(primary ? Ice : Color.FromArgb(100, 169, 215, 245)),
        Foreground = B(primary ? Color.FromArgb(255, 12, 30, 46) : White),
        BorderBrush = B(primary ? Ice : Edge), BorderThickness = new Thickness(1), FontSize = 12
    };

    private async Task MessageAsync(string message)
    {
        var dialog = new ContentDialog { XamlRoot = ((FrameworkElement)Content).XamlRoot, Title = "HPTunnel", Content = message, CloseButtonText = T("باشه", "OK"), RequestedTheme = ElementTheme.Dark };
        await dialog.ShowAsync();
    }

    private string T(string fa, string en) => _fa ? fa : en;
    private static SolidColorBrush B(Color color) => new(color);
}
