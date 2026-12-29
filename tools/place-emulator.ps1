# Centra el emulador en el monitor de esta consola y lo lleva a su escritorio virtual.
# Es una comodidad: si algo falla, avisa y no detiene nada.
Add-Type -AssemblyName System.Windows.Forms
if (-not ('LiveKeysWindow' -as [type])) {
    Add-Type @'
using System;
using System.Runtime.InteropServices;

public static class LiveKeysWindow {
    [StructLayout(LayoutKind.Sequential)] public struct Rect { public int Left, Top, Right, Bottom; }
    [DllImport("user32.dll")] static extern bool GetWindowRect(IntPtr h, out Rect r);
    [DllImport("user32.dll")] static extern bool SetWindowPos(IntPtr h, IntPtr after, int x, int y, int w, int ht, uint flags);

    public static void Center(IntPtr h, int x, int y, int width, int height) {
        Rect r; GetWindowRect(h, out r);
        int left = x + (width - (r.Right - r.Left)) / 2, top = y + (height - (r.Bottom - r.Top)) / 2;
        SetWindowPos(h, IntPtr.Zero, Math.Max(x, left), Math.Max(y, top), 0, 0, 0x0015); // sin tamaño, orden ni foco
    }

    [ComImport, Guid("a5cd92ff-29be-454c-8d04-d82879fb3f1b"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IDesktopManager {
        [PreserveSig] int IsOnCurrent(IntPtr h, out int on);
        [PreserveSig] int GetId(IntPtr h, out Guid id);
    }
    [ComImport, Guid("aa509086-5ca9-4c25-8f95-589d3c07b48a")] class DesktopManager {}

    // Windows no ofrece una API pública para mover ventanas ajenas entre escritorios.
    // Estas interfaces internas valen para Windows 10 2004-22H2; en otras, QueryService falla.
    [ComImport, Guid("6d5140c1-7436-11ce-8034-00aa006009fa"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IProvider { void QueryService(ref Guid service, ref Guid iid, [MarshalAs(UnmanagedType.IUnknown)] out object result); }
    [ComImport, Guid("1841c6d7-4f9d-42c0-af41-8747538f10e5"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IViews { void A(); void B(); void C(); void GetViewForHwnd(IntPtr h, out IntPtr view); }
    [ComImport, Guid("f31574d6-b682-4cdc-bd56-1827860abec6"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
    interface IInternal {
        void GetCount(); void MoveViewToDesktop(IntPtr view, IntPtr desktop); void C(); void D(); void E();
        void F(); void G(); void H(); void I(); void FindDesktop(ref Guid id, out IntPtr desktop);
    }

    public static Guid DesktopOf(IntPtr h) {
        Guid id; Marshal.ThrowExceptionForHR(((IDesktopManager)new DesktopManager()).GetId(h, out id)); return id;
    }

    // Devuelve true si tuvo que moverla.
    public static bool MoveToDesktopOf(IntPtr window, IntPtr reference) {
        Guid target = DesktopOf(reference);
        if (DesktopOf(window) == target) return false;
        var shell = (IProvider)Activator.CreateInstance(Type.GetTypeFromCLSID(new Guid("c2f03a33-21f5-47fa-b4bb-156362a2f239")));
        Guid viewsId = typeof(IViews).GUID, internalId = typeof(IInternal).GUID;
        Guid service = new Guid("c5e0cdca-7b6e-41b2-9fc4-d93975cc467b");
        object views, manager;
        shell.QueryService(ref viewsId, ref viewsId, out views);
        shell.QueryService(ref service, ref internalId, out manager);
        IntPtr view, desktop;
        ((IViews)views).GetViewForHwnd(window, out view);
        ((IInternal)manager).FindDesktop(ref target, out desktop);
        ((IInternal)manager).MoveViewToDesktop(view, desktop);
        return true;
    }
}
'@
}

try {
    $deadline = (Get-Date).AddSeconds(20)
    do {
        $window = (Get-Process qemu-system-x86_64 -ErrorAction SilentlyContinue | Select-Object -First 1).MainWindowHandle
        if (-not $window) { Start-Sleep -Milliseconds 200 }
    } until ($window -or (Get-Date) -gt $deadline)
    if (-not $window) { throw 'no apareció la ventana del emulador' }
    # Windows tarda un instante en asignarle escritorio a una ventana nueva.
    while ([LiveKeysWindow]::DesktopOf($window) -eq [guid]::Empty -and (Get-Date) -lt $deadline) { Start-Sleep -Milliseconds 100 }

    # La consola es el primer proceso antecesor con ventana.
    $console = [IntPtr]::Zero
    $process = Get-Process -Id $PID
    while ($process -and $process.Name -ne 'explorer') {
        if ($process.MainWindowHandle -ne 0) { $console = $process.MainWindowHandle; break }
        $process = $process.Parent
    }
    if ($console -ne [IntPtr]::Zero) {
        if ([LiveKeysWindow]::MoveToDesktopOf($window, $console)) { Write-Host 'Emulador llevado al escritorio de esta consola' }
        $area = [System.Windows.Forms.Screen]::FromHandle($console).WorkingArea
    } else {
        $area = [System.Windows.Forms.Screen]::PrimaryScreen.WorkingArea
    }
    [LiveKeysWindow]::Center($window, $area.X, $area.Y, $area.Width, $area.Height)
} catch {
    Write-Warning "No se pudo acomodar la ventana del emulador: $_"
}
