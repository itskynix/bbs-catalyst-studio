package mchorse.bbs_mod.film.dialogue;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class ScriptReader
{
    public static final int MAX_TEXT = 200000;

    public static Path converter()
    {
        boolean windows = File.separatorChar == '\\';
        String binary = windows ? "pdftotext.exe" : "pdftotext";

        if (windows)
        {
            for (String folder : new String[] {"ProgramFiles", "ProgramW6432", "LOCALAPPDATA"})
            {
                String root = System.getenv(folder);
                if (root != null)
                {
                    for (String sub : new String[] {"Git", "Programs/Git"})
                    {
                        Path path = Path.of(root, sub, "mingw64", "bin", binary);

                        if (Files.isRegularFile(path))
                        {
                            return path;
                        }
                    }
                }
            }
        }

        String search = System.getenv("PATH");
        if (search != null)
        {
            for (String entry : search.split(File.pathSeparator))
            {
                Path path = Path.of(entry.replace("\"", ""), binary);

                if (path.isAbsolute() && Files.isRegularFile(path) && Files.isExecutable(path))
                {
                    return path;
                }
            }
        }

        return null;
    }

    public static String read(Path path, Path converter) throws Exception
    {
        if (!Files.isRegularFile(path) || Files.size(path) > 64L * 1024 * 1024)
        {
            throw new IOException();
        }

        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        String text;

        if (name.endsWith(".pdf"))
        {
            text = pdf(path, converter);
        }
        else if (name.endsWith(".docx"))
        {
            text = docx(path);
        }
        else
        {
            if (Files.size(path) > MAX_TEXT * 4 || !name.matches(".*\\.(txt|md|markdown|srt)"))
            {
                throw new IOException();
            }

            text = Files.readString(path, StandardCharsets.UTF_8);
        }

        if (text.length() > MAX_TEXT)
        {
            throw new IOException();
        }

        return text.replace("\ufeff", "").replace("\r\n", "\n").replace('\r', '\n');
    }

    private static String pdf(Path path, Path converter) throws Exception
    {
        if (converter == null)
        {
            throw new IOException();
        }

        Process process = new ProcessBuilder(converter.toString(), "-layout", "-enc", "UTF-8", "-nopgbrk", path.toAbsolutePath().toString(), "-")
            .redirectError(ProcessBuilder.Redirect.DISCARD).start();

        try (InputStream stream = process.getInputStream())
        {
            process.getOutputStream().close();
            process.onExit().orTimeout(30, TimeUnit.SECONDS).exceptionally(error ->
            {
                process.destroyForcibly();
                return null;
            });

            byte[] bytes = stream.readNBytes(MAX_TEXT * 4 + 1);
            if (bytes.length > MAX_TEXT * 4 || !process.waitFor(2, TimeUnit.SECONDS) || process.exitValue() != 0)
            {
                throw new IOException();
            }

            return new String(bytes, StandardCharsets.UTF_8);
        }
        finally
        {
            if (process.isAlive())
            {
                process.destroyForcibly();
            }
        }
    }

    private static String docx(Path path) throws Exception
    {
        try (ZipFile file = new ZipFile(path.toFile()))
        {
            ZipEntry document = file.getEntry("word/document.xml");
            if (document == null || document.getSize() > 8388608 || document.getSize() < 0)
            {
                throw new IOException();
            }

            XMLInputFactory factory = XMLInputFactory.newFactory();
            factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            StringBuilder text = new StringBuilder();

            try (InputStream stream = file.getInputStream(document))
            {
                XMLStreamReader xml = factory.createXMLStreamReader(stream);
                while (xml.hasNext())
                {
                    int event = xml.next();
                    if (event == XMLStreamConstants.START_ELEMENT)
                    {
                        switch (xml.getLocalName())
                        {
                            case "t" -> text.append(xml.getElementText());
                            case "br" -> text.append('\n');
                            case "tab" -> text.append(' ');
                        }
                    }
                    else if (event == XMLStreamConstants.END_ELEMENT && xml.getLocalName().equals("p"))
                    {
                        text.append('\n');
                    }
                }
                xml.close();
            }

            return text.toString();
        }
    }
}
