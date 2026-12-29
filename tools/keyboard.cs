// Teclado MIDI para tocar con el teclado del PC. Lo abre keyboard.ps1 (C# 5, .NET Framework).
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Linq;
using System.Runtime.InteropServices;
using System.Text;
using System.Windows.Forms;

interface IMidiOut : IDisposable { bool Send(byte a, byte b, byte c); }

// Dispositivo MIDI de Windows; el teléfono aparece aquí al ponerlo en modo USB "MIDI".
class WindowsMidiOut : IMidiOut {
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    struct Caps {
        public ushort mid, pid; public uint version;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 32)] public string name;
        public ushort technology, voices, notes, channelMask; public uint support;
    }
    [DllImport("winmm.dll")] static extern uint midiOutGetNumDevs();
    [DllImport("winmm.dll", CharSet = CharSet.Unicode)] static extern uint midiOutGetDevCapsW(UIntPtr id, out Caps caps, int size);
    [DllImport("winmm.dll")] static extern uint midiOutOpen(out IntPtr handle, uint id, IntPtr callback, IntPtr instance, uint flags);
    [DllImport("winmm.dll")] static extern uint midiOutShortMsg(IntPtr handle, uint message);
    [DllImport("winmm.dll")] static extern uint midiOutReset(IntPtr handle);
    [DllImport("winmm.dll")] static extern uint midiOutClose(IntPtr handle);

    readonly IntPtr handle;

    public static List<string> Names() {
        var names = new List<string>();
        for (uint i = 0; i < midiOutGetNumDevs(); i++) {
            Caps caps;
            names.Add(midiOutGetDevCapsW((UIntPtr)i, out caps, Marshal.SizeOf(typeof(Caps))) == 0 ? caps.name : "");
        }
        return names;
    }
    public WindowsMidiOut(string name) {
        int id = Names().IndexOf(name);
        if (id < 0 || midiOutOpen(out handle, (uint)id, IntPtr.Zero, IntPtr.Zero, 0) != 0)
            throw new Exception("no se pudo abrir " + name);
    }
    public bool Send(byte a, byte b, byte c) { return midiOutShortMsg(handle, (uint)(a | b << 8 | c << 16)) == 0; }
    public void Dispose() { midiOutReset(handle); midiOutClose(handle); }
}

// Teclado virtual de la app en el emulador, por una sola conexión adb que queda abierta.
class EmulatorMidiOut : IMidiOut {
    readonly Process shell;
    public EmulatorMidiOut(string adb) {
        shell = Process.Start(new ProcessStartInfo(adb, "-e shell") {
            UseShellExecute = false, CreateNoWindow = true, RedirectStandardInput = true });
        if (shell.WaitForExit(300)) throw new Exception("el emulador no está abierto");
    }
    public bool Send(byte a, byte b, byte c) {
        if (shell.HasExited) return false;
        try {
            shell.StandardInput.Write(string.Format(
                "am broadcast -n com.livekeys.app/.MidiCommand --es hex '{0:X2} {1:X2} {2:X2}' >/dev/null 2>&1\n", a, b, c));
            shell.StandardInput.Flush();
            return true;
        } catch (System.IO.IOException) { return false; }
    }
    public void Dispose() { try { shell.StandardInput.Close(); } catch (System.IO.IOException) { } }
}

public class KeyboardForm : Form, IMessageFilter {
    const string Emulator = "Emulador";
    // Posición física de la tecla (scancode) -> semitono: no depende del idioma del teclado.
    static readonly int[] Low = { 0x2C, 0x1F, 0x2D, 0x20, 0x2E, 0x2F, 0x22, 0x30, 0x23, 0x31, 0x24, 0x32, 0x33, 0x26, 0x34, 0x27, 0x35 };
    static readonly int[] High = { 0x10, 0x03, 0x11, 0x04, 0x12, 0x13, 0x06, 0x14, 0x07, 0x15, 0x08, 0x16, 0x17, 0x0A, 0x18, 0x0B, 0x19 };
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] static extern int GetKeyNameText(int lParam, StringBuilder text, int size);
    [DllImport("user32.dll")] static extern bool SetProcessDPIAware();

    readonly Dictionary<int, int> semitones = new Dictionary<int, int>();
    readonly Dictionary<int, int> held = new Dictionary<int, int>(); // scancode (o -1, el mouse) -> nota
    readonly ComboBox target = new ComboBox { DropDownStyle = ComboBoxStyle.DropDownList };
    readonly Label info = new Label { ForeColor = Color.White, TextAlign = ContentAlignment.MiddleLeft };
    readonly float scale;
    readonly string adb;
    IMidiOut output;
    string error;
    int octave = 4, velocity = 100;
    bool sustain;

    public static void Run(string adb, string first) {
        SetProcessDPIAware();
        Application.EnableVisualStyles();
        Application.Run(new KeyboardForm(adb, first));
    }

    KeyboardForm(string adb, string first) {
        this.adb = adb;
        using (var g = CreateGraphics()) scale = g.DpiX / 96f;
        for (int i = 0; i < Low.Length; i++) semitones[Low[i]] = i;
        for (int i = 0; i < High.Length; i++) semitones[High[i]] = i + 12;
        Text = "Teclado MIDI - Live Keys";
        BackColor = Color.FromArgb(31, 41, 55);
        Font = new Font("Segoe UI", 10);
        DoubleBuffered = true;
        FormBorderStyle = FormBorderStyle.FixedSingle;
        MaximizeBox = false;
        ClientSize = new Size(S(850), S(260));
        StartPosition = FormStartPosition.Manual;
        var area = Screen.FromPoint(Cursor.Position).WorkingArea;
        Location = new Point(area.Left + (area.Width - Width) / 2, area.Bottom - Height);
        target.SetBounds(S(10), S(10), S(230), S(28));
        info.SetBounds(S(255), S(4), S(585), S(44));
        Controls.Add(target);
        Controls.Add(info);
        target.DropDown += delegate { FillTargets(); };
        FillTargets();
        target.SelectedIndexChanged += delegate { Open(); };
        int index = target.Items.IndexOf(first);
        target.SelectedIndex = index < 0 ? 0 : index;
        Deactivate += delegate { ReleaseAll(); }; // Al cambiar de ventana no llega el "soltar".
        FormClosed += delegate { ReleaseAll(); if (output != null) output.Dispose(); };
        Application.AddMessageFilter(this);
    }

    int S(int value) { return (int)(value * scale); }

    void FillTargets() {
        object selected = target.SelectedItem;
        target.Items.Clear();
        target.Items.Add(Emulator);
        foreach (string name in WindowsMidiOut.Names()) target.Items.Add(name);
        if (selected != null && target.Items.Contains(selected)) target.SelectedItem = selected;
    }

    void Open() {
        ReleaseAll();
        if (output != null) output.Dispose();
        output = null;
        error = null;
        string name = (string)target.SelectedItem;
        try { output = name == Emulator ? (IMidiOut)new EmulatorMidiOut(adb) : new WindowsMidiOut(name); }
        catch (Exception e) { error = e.Message; }
        ShowInfo();
    }

    void Send(int a, int b, int c) {
        if (output != null && !output.Send((byte)a, (byte)b, (byte)c)) error = "se perdió la conexión; vuelve a elegir el destino";
    }

    void Press(int key, int note) {
        if (held.ContainsKey(key) || note < 0 || note > 127) return;
        held[key] = note;
        Send(0x90, note, velocity);
        ShowInfo();
    }

    void Release(int key) {
        int note;
        if (!held.TryGetValue(key, out note)) return;
        held.Remove(key);
        if (!held.ContainsValue(note)) Send(0x80, note, 0);
        ShowInfo();
    }

    void SetSustain(bool on) {
        if (sustain == on) return;
        sustain = on;
        Send(0xB0, 64, on ? 127 : 0);
        ShowInfo();
    }

    void ReleaseAll() {
        foreach (int key in held.Keys.ToList()) Release(key);
        SetSustain(false);
    }

    void ShowInfo() {
        info.ForeColor = error == null ? Color.White : Color.Salmon;
        info.Text = error != null ? "Sin enviar: " + error
            : "Octava " + octave + " (↑ ↓)    Fuerza " + velocity + " (← →)    Pedal " + (sustain ? "PISADO" : "suelto") + " (espacio)";
        Invalidate();
    }

    public bool PreFilterMessage(ref Message m) {
        const int KeyDownMessage = 0x100, KeyUpMessage = 0x101;
        if (m.Msg != KeyDownMessage && m.Msg != KeyUpMessage) return false;
        bool down = m.Msg == KeyDownMessage;
        long bits = m.LParam.ToInt64();
        bool repeat = down && (bits & (1 << 30)) != 0;
        int scan = (int)(bits >> 16) & 0xFF;
        bool extended = (bits & (1 << 24)) != 0;
        var key = (Keys)m.WParam.ToInt32();
        int semitone;
        if (key == Keys.Space) SetSustain(down);
        else if (down && key == Keys.Up) { octave = Math.Min(8, octave + 1); ShowInfo(); }
        else if (down && key == Keys.Down) { octave = Math.Max(0, octave - 1); ShowInfo(); }
        else if (down && key == Keys.Right) { velocity = Math.Min(127, velocity + 9); ShowInfo(); }
        else if (down && key == Keys.Left) { velocity = Math.Max(1, velocity - 9); ShowInfo(); }
        else if (!extended && semitones.TryGetValue(scan, out semitone)) {
            if (!down) Release(scan);
            else if (!repeat) Press(scan, 12 * (octave + 1) + semitone);
        }
        return true;
    }

    static bool IsBlack(int semitone) { return "010100101010"[semitone % 12] == '1'; }

    Rectangle KeyBounds(int semitone) {
        const int whites = 17; // Dos octavas y una tercera: de do a mi.
        int before = Enumerable.Range(0, semitone).Count(i => !IsBlack(i));
        float width = (ClientSize.Width - S(20)) / (float)whites;
        int top = S(54), height = ClientSize.Height - top - S(10);
        return IsBlack(semitone)
            ? new Rectangle((int)(S(10) + before * width - width * 0.3f), top, (int)(width * 0.6f), (int)(height * 0.6f))
            : new Rectangle((int)(S(10) + before * width), top, (int)width - 1, height);
    }

    int SemitoneAt(Point p) {
        return Enumerable.Range(0, 29).OrderByDescending(IsBlack).Where(i => KeyBounds(i).Contains(p)).DefaultIfEmpty(-1).First();
    }

    protected override void OnMouseDown(MouseEventArgs e) {
        int semitone = SemitoneAt(e.Location);
        if (semitone >= 0) Press(-1, 12 * (octave + 1) + semitone);
    }
    protected override void OnMouseUp(MouseEventArgs e) { Release(-1); }

    protected override void OnPaint(PaintEventArgs e) {
        var format = new StringFormat { Alignment = StringAlignment.Center, LineAlignment = StringAlignment.Far };
        foreach (int i in Enumerable.Range(0, 29).OrderBy(IsBlack)) {
            var bounds = KeyBounds(i);
            bool on = held.ContainsValue(12 * (octave + 1) + i);
            using (var brush = new SolidBrush(on ? Color.FromArgb(74, 158, 230) : IsBlack(i) ? Color.Black : Color.White))
                e.Graphics.FillRectangle(brush, bounds);
            string label = string.Join("\n", semitones.Where(p => p.Value == i).Select(p => KeyName(p.Key)).ToArray());
            bounds.Height -= S(5);
            e.Graphics.DrawString(label, Font, IsBlack(i) && !on ? Brushes.White : Brushes.Black, bounds, format);
        }
    }

    static string KeyName(int scan) {
        var text = new StringBuilder(32);
        GetKeyNameText(scan << 16, text, text.Capacity);
        return text.ToString();
    }
}
