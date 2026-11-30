package mchorse.bbs_mod.ui.utils;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.platform.win32.COM.COMUtils;
import com.sun.jna.platform.win32.COM.Unknown;
import com.sun.jna.platform.win32.Guid;
import com.sun.jna.platform.win32.Ole32;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;

class WindowsFolderDialog
{
    private static final Guid.GUID CLSID_FILE_OPEN_DIALOG = new Guid.GUID("{DC1C5A9C-E88A-4DDE-A5A1-60F82A20AEF7}");
    private static final Guid.GUID IID_FILE_OPEN_DIALOG = new Guid.GUID("{D57C7288-D4AD-4768-BE02-9D969532D960}");
    private static final Guid.GUID IID_SHELL_ITEM = new Guid.GUID("{43826D1E-E718-42EE-BC55-A1E261C37BFE}");

    private static final int CLSCTX_INPROC_SERVER = 0x1;
    private static final int FOS_PICKFOLDERS = 0x20;
    private static final int FOS_FORCEFILESYSTEM = 0x40;
    private static final int SIGDN_FILESYSPATH = 0x80058000;

    public static String pick(String title, String folder)
    {
        WinNT.HRESULT initialized = Ole32.INSTANCE.CoInitializeEx(null, Ole32.COINIT_APARTMENTTHREADED);
        boolean owned = COMUtils.SUCCEEDED(initialized);

        try
        {
            PointerByReference created = new PointerByReference();
            WinNT.HRESULT hr = Ole32.INSTANCE.CoCreateInstance(CLSID_FILE_OPEN_DIALOG, null, CLSCTX_INPROC_SERVER, IID_FILE_OPEN_DIALOG, created);

            if (COMUtils.FAILED(hr))
            {
                throw new RuntimeException("Couldn't create the file open dialog: " + hr.intValue());
            }

            FileDialog dialog = new FileDialog(created.getValue());

            try
            {
                return pick(dialog, title, folder);
            }
            finally
            {
                dialog.Release();
            }
        }
        finally
        {
            if (owned)
            {
                Ole32.INSTANCE.CoUninitialize();
            }
        }
    }

    private static String pick(FileDialog dialog, String title, String folder)
    {
        IntByReference options = new IntByReference();

        dialog.getOptions(options);
        dialog.setOptions(options.getValue() | FOS_PICKFOLDERS | FOS_FORCEFILESYSTEM);

        if (title != null)
        {
            dialog.setTitle(new WString(title));
        }

        setFolder(dialog, folder);

        if (COMUtils.FAILED(dialog.show(null)))
        {
            return null;
        }

        PointerByReference picked = new PointerByReference();

        if (COMUtils.FAILED(dialog.getResult(picked)))
        {
            return null;
        }

        ShellItem item = new ShellItem(picked.getValue());

        try
        {
            PointerByReference name = new PointerByReference();

            if (COMUtils.FAILED(item.getDisplayName(SIGDN_FILESYSPATH, name)))
            {
                return null;
            }

            Pointer pointer = name.getValue();

            try
            {
                return pointer.getWideString(0);
            }
            finally
            {
                Ole32.INSTANCE.CoTaskMemFree(pointer);
            }
        }
        finally
        {
            item.Release();
        }
    }

    private static void setFolder(FileDialog dialog, String folder)
    {
        if (folder == null || folder.isEmpty())
        {
            return;
        }

        try
        {
            PointerByReference item = new PointerByReference();
            WinNT.HRESULT hr = Shell.INSTANCE.SHCreateItemFromParsingName(new WString(folder), null, IID_SHELL_ITEM, item);

            if (COMUtils.SUCCEEDED(hr))
            {
                ShellItem shellItem = new ShellItem(item.getValue());

                dialog.setFolder(shellItem.getPointer());
                shellItem.Release();
            }
        }
        catch (Throwable t)
        {
            t.printStackTrace();
        }
    }

    private interface Shell extends StdCallLibrary
    {
        Shell INSTANCE = Native.load("shell32", Shell.class);

        WinNT.HRESULT SHCreateItemFromParsingName(WString path, Pointer bindContext, Guid.GUID riid, PointerByReference item);
    }

    private static class FileDialog extends Unknown
    {
        public FileDialog(Pointer pointer)
        {
            super(pointer);
        }

        public WinNT.HRESULT show(Pointer owner)
        {
            return hresult(this._invokeNativeInt(3, new Object[] {this.getPointer(), owner}));
        }

        public WinNT.HRESULT setOptions(int options)
        {
            return hresult(this._invokeNativeInt(9, new Object[] {this.getPointer(), options}));
        }

        public WinNT.HRESULT getOptions(IntByReference options)
        {
            return hresult(this._invokeNativeInt(10, new Object[] {this.getPointer(), options}));
        }

        public WinNT.HRESULT setFolder(Pointer item)
        {
            return hresult(this._invokeNativeInt(12, new Object[] {this.getPointer(), item}));
        }

        public WinNT.HRESULT setTitle(WString title)
        {
            return hresult(this._invokeNativeInt(17, new Object[] {this.getPointer(), title}));
        }

        public WinNT.HRESULT getResult(PointerByReference item)
        {
            return hresult(this._invokeNativeInt(20, new Object[] {this.getPointer(), item}));
        }
    }

    private static class ShellItem extends Unknown
    {
        public ShellItem(Pointer pointer)
        {
            super(pointer);
        }

        public WinNT.HRESULT getDisplayName(int form, PointerByReference name)
        {
            return hresult(this._invokeNativeInt(5, new Object[] {this.getPointer(), form, name}));
        }
    }

    private static WinNT.HRESULT hresult(int value)
    {
        return new WinNT.HRESULT(value);
    }
}
