package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.FormProperties;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.resources.AssetProvider;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueForm;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueLinks;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.repos.FilmRepository;
import mchorse.bbs_mod.utils.repos.IRepository;
import mchorse.bbs_mod.utils.resources.FilteredLink;
import mchorse.bbs_mod.utils.resources.LinkUtils;
import mchorse.bbs_mod.utils.resources.MultiLink;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;

final class FilmPackReport
{
    private final AssetProvider provider = BBSMod.getProvider();
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Map<String, Path> assets = new LinkedHashMap<>();
    private final Map<String, Path> models = new LinkedHashMap<>();

    static void loadSnapshot(String id, Consumer<Film> callback)
    {
        IRepository<?> repository = ContentType.FILMS.getRepository();

        if (repository instanceof FilmRepository remote)
        {
            remote.loadSnapshot(id, callback);
        }
        else
        {
            repository.load(id, (value) -> callback.accept(value instanceof Film film ? film : null));
        }
    }

    static List<Entry> scan(Film film)
    {
        FilmPackReport report = new FilmPackReport();

        report.visit(film);

        List<Entry> entries = new ArrayList<>(report.entries.values());

        entries.sort(Comparator.comparing(Entry::status).thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER));

        return entries;
    }

    static ExportPlan plan(Film film) throws IOException
    {
        FilmPackReport report = new FilmPackReport();

        report.visit(film);

        Path root = BBSMod.getAssetsFolder().toPath().toRealPath();

        for (Path model : report.models.values())
        {
            try (Stream<Path> paths = Files.walk(model, 13))
            {
                paths.filter((path) -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)).forEach((path) ->
                {
                    String relative = root.relativize(path).toString().replace(File.separatorChar, '/');

                    if (FilmPackArchive.supportedAsset(relative))
                    {
                        report.assets.putIfAbsent(relative, path);
                    }
                });
            }
            catch (UncheckedIOException e)
            {
                throw e.getCause();
            }
        }

        int omitted = (int) report.entries.values().stream().filter((entry) -> entry.status() != Status.PACKABLE).count();

        return new ExportPlan(report.assets, omitted);
    }

    private void visit(BaseValue value)
    {
        if (value instanceof ModelForm form && !form.model.get().isEmpty())
        {
            this.addModel(form.model.get());
        }

        if (value instanceof Clips clips)
        {
            clips.get().forEach(this::visit);
        }
        else if (value instanceof BaseValueGroup group)
        {
            group.getAll().forEach(this::visit);

            if (group instanceof FormProperties properties)
            {
                properties.tracks.values().forEach(this::visit);
            }
        }
        else if (value instanceof ValueForm form)
        {
            this.visit(form.get());
        }
        else if (value instanceof ValueLink link)
        {
            this.addLink(link.get());
        }
        else if (value instanceof ValueLinks links)
        {
            links.get().values().forEach(this::addLink);
        }
        else if (value instanceof Keyframe<?> keyframe)
        {
            if (keyframe.getValue() instanceof Link link)
            {
                this.addLink(link);
            }
            else if (keyframe.getValue() instanceof Form form)
            {
                this.visit(form);
            }
        }
    }

    private void addModel(String id)
    {
        String name = "models/" + id;

        if (this.entries.containsKey(name))
        {
            return;
        }

        Link folder = Link.assets(name);
        Status status = Status.MISSING;

        if (id.indexOf('\\') < 0 && id.indexOf(':') < 0
            && Arrays.stream(id.split("/", -1)).noneMatch((part) -> part.isEmpty() || part.equals(".") || part.equals("..")))
        {
            List<Link> files = this.provider.getLinksFromPath(folder, false).stream()
                .filter((link) -> link.parent().equals(folder) && BBSModClient.getModels().isRelodable(link))
                .filter((link) -> !link.path.endsWith("/config.json") && !link.path.endsWith(".animation.json"))
                .toList();

            if (!files.isEmpty())
            {
                Path modelFile = files.stream().map(this::getPackableFile).filter(Objects::nonNull).findFirst().orElse(null);

                status = modelFile == null ? Status.EXTERNAL : Status.PACKABLE;

                if (modelFile != null)
                {
                    this.models.put(name, modelFile.getParent());
                    MapType config = BBSModClient.getModels().loadConfig(folder);

                    if (config != null)
                    {
                        this.addLink(LinkUtils.create(config.get("texture")));
                    }
                }
            }
        }

        this.entries.put(name, new Entry(name, status));
    }

    private void addLink(Link link)
    {
        if (link instanceof MultiLink multi)
        {
            for (FilteredLink child : multi.children)
            {
                this.addLink(child.path);
            }
        }
        else if (link != null && !Link.COLOR.equals(link.source) && !this.entries.containsKey(link.toString()))
        {
            Status status = Status.MISSING;
            Path file = this.getPackableFile(link);

            if (file != null)
            {
                status = Status.PACKABLE;
                this.assets.put(link.path, file);
            }
            else if (this.provider.hasAsset(link))
            {
                status = Status.EXTERNAL;
            }

            this.entries.put(link.toString(), new Entry(link.toString(), status));
        }
    }

    private Path getPackableFile(Link link)
    {
        if (!Link.isAssets(link) || !FilmPackArchive.supportedAsset(link.path))
        {
            return null;
        }

        File file = this.provider.getFile(link);

        if (file == null || !file.isFile())
        {
            return null;
        }

        try
        {
            Path root = BBSMod.getAssetsFolder().toPath().toRealPath();
            Path actual = file.toPath().toRealPath();

            return root.resolve(link.path).equals(actual) ? actual : null;
        }
        catch (IOException e)
        {
            return null;
        }
    }

    enum Status
    {
        MISSING, EXTERNAL, PACKABLE
    }

    record Entry(String name, Status status)
    {}

    record ExportPlan(Map<String, Path> assets, int omitted)
    {}
}
