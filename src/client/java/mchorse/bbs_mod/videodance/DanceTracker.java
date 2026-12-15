package mchorse.bbs_mod.videodance;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class DanceTracker
{
    private static final int PATIENCE = 8;
    private static final int BINS = 6;
    private static final int SHADES = 4;
    private static final float LIKENESS = 0.3F;
    private static final float MARGIN = 0.05F;
    private static final float DUPLICATE = 0.55F;

    private final Slot[] slots;

    public DanceTracker(int dancers)
    {
        this.slots = new Slot[dancers];

        for (int i = 0; i < dancers; i++)
        {
            this.slots[i] = new Slot();
        }
    }

    public static Sight look(DanceImage image, List<float[]> detections, boolean cut)
    {
        List<float[]> looks = new ArrayList<>();

        for (float[] box : detections)
        {
            looks.add(appearance(image, box));
        }

        return new Sight(detections, looks, cut);
    }

    public float[][][] track(List<Sight> sights)
    {
        float[][][] result = new float[sights.size()][][];

        if (sights.isEmpty())
        {
            return result;
        }

        int anchor = this.anchor(sights);

        result[anchor] = this.step(sights.get(anchor), false);

        Slot[] start = this.copy();

        for (int i = anchor + 1; i < sights.size(); i++)
        {
            result[i] = this.step(sights.get(i), sights.get(i).cut);
        }

        System.arraycopy(start, 0, this.slots, 0, start.length);

        for (Slot slot : this.slots)
        {
            slot.speedX = 0F;
            slot.speedY = 0F;
        }

        for (int i = anchor - 1; i >= 0; i--)
        {
            result[i] = this.step(sights.get(i), sights.get(i + 1).cut);
        }

        return result;
    }

    private int anchor(List<Sight> sights)
    {
        int best = 0;
        int longest = 0;
        int most = 0;
        int run = 0;

        for (int i = 0; i < sights.size(); i++)
        {
            int count = this.candidates(sights.get(i)).size();

            run = count >= this.slots.length && !sights.get(i).cut ? run + 1 : 0;

            if (run > longest)
            {
                longest = run;
                best = i - run + 1;
            }
            else if (longest == 0 && count > most)
            {
                most = count;
                best = i;
            }
        }

        return best;
    }

    private Slot[] copy()
    {
        Slot[] copy = new Slot[this.slots.length];

        for (int i = 0; i < copy.length; i++)
        {
            Slot slot = this.slots[i];
            Slot other = new Slot();

            other.box = slot.box;
            other.look = slot.look == null ? null : slot.look.clone();
            other.missed = slot.missed;
            copy[i] = other;
        }

        return copy;
    }

    private float[][] step(Sight sight, boolean cut)
    {
        if (cut)
        {
            for (Slot slot : this.slots)
            {
                slot.missed = PATIENCE + 1;
                slot.speedX = 0F;
                slot.speedY = 0F;
            }
        }

        List<Candidate> candidates = this.candidates(sight);
        float[][] result = new float[this.slots.length][];
        boolean[] taken = new boolean[candidates.size()];

        this.match(candidates, result, taken, true);
        this.match(candidates, result, taken, false);
        this.begin(candidates, result, taken);
        this.update(candidates, result);

        return result;
    }

    private List<Candidate> candidates(Sight sight)
    {
        List<float[]> detections = sight.boxes;
        float tallest = 0F;

        for (float[] box : detections)
        {
            tallest = Math.max(tallest, box[3] - box[1]);
        }

        float lowest = tallest * (this.slots.length == 1 ? 0.6F : 0.4F);
        List<float[]> boxes = new ArrayList<>();

        for (float[] box : detections)
        {
            if (box[3] - box[1] >= lowest)
            {
                boxes.add(box);
            }
        }

        boxes.sort(Comparator.comparingDouble((box) -> -area(box)));

        if (boxes.size() > this.slots.length + 3)
        {
            boxes = new ArrayList<>(boxes.subList(0, this.slots.length + 3));
        }

        float largest = boxes.isEmpty() ? 1F : area(boxes.get(0));

        boxes.sort(Comparator.comparingDouble((box) -> box[0] + box[2]));

        List<Candidate> candidates = new ArrayList<>();

        for (int i = 0; i < boxes.size(); i++)
        {
            float[] box = boxes.get(i);
            float order = boxes.size() > 1 ? i / (float) (boxes.size() - 1) : 0.5F;

            candidates.add(new Candidate(box, sight.looks.get(sight.boxes.indexOf(box)), order, area(box) / largest));
        }

        return candidates;
    }

    private void match(List<Candidate> candidates, float[][] result, boolean[] taken, boolean following)
    {
        List<float[]> pairs = new ArrayList<>();

        for (int s = 0; s < this.slots.length; s++)
        {
            Slot slot = this.slots[s];

            if (result[s] != null || slot.box == null || (slot.missed <= PATIENCE) != following)
            {
                continue;
            }

            for (int c = 0; c < candidates.size(); c++)
            {
                if (taken[c])
                {
                    continue;
                }

                Candidate candidate = candidates.get(c);
                float cost;

                if (following)
                {
                    float height = Math.max(1F, slot.box[3] - slot.box[1]);
                    float away = (float) Math.hypot(
                        centreX(candidate.box) - centreX(slot.box) - slot.speedX,
                        centreY(candidate.box) - centreY(slot.box) - slot.speedY
                    ) / height;

                    if (away > 0.6F + slot.missed * 0.1F)
                    {
                        continue;
                    }

                    cost = away + 0.8F * difference(slot.look, candidate.look);
                }
                else
                {
                    float unlike = difference(slot.look, candidate.look);
                    float place = 0F;

                    if (this.slots.length == 1)
                    {
                        place = 1F - candidate.size;
                    }
                    else if (candidates.size() >= this.slots.length)
                    {
                        place = Math.abs(s / (float) (this.slots.length - 1) - candidate.order);
                    }

                    if (this.slots.length > 1 && candidates.size() < this.slots.length && (unlike > LIKENESS || candidate.size < 0.3F || this.confusable(s, candidate, unlike)))
                    {
                        continue;
                    }

                    cost = unlike + 0.5F * place;
                }

                pairs.add(new float[] {cost, s, c});
            }
        }

        pairs.sort(Comparator.comparingDouble((pair) -> pair[0]));

        for (float[] pair : pairs)
        {
            int s = (int) pair[1];
            int c = (int) pair[2];

            if (result[s] == null && !taken[c] && !duplicate(result, candidates.get(c).box))
            {
                result[s] = candidates.get(c).box;
                taken[c] = true;
            }
        }
    }

    private static boolean duplicate(float[][] result, float[] box)
    {
        for (float[] other : result)
        {
            if (other != null && overlap(other, box) > DUPLICATE)
            {
                return true;
            }
        }

        return false;
    }

    private boolean confusable(int index, Candidate candidate, float unlike)
    {
        for (int i = 0; i < this.slots.length; i++)
        {
            if (i != index && this.slots[i].look != null && difference(this.slots[i].look, candidate.look) < unlike + MARGIN)
            {
                return true;
            }
        }

        return false;
    }

    private void begin(List<Candidate> candidates, float[][] result, boolean[] taken)
    {
        List<Integer> free = new ArrayList<>();

        for (int c = 0; c < candidates.size(); c++)
        {
            if (!taken[c])
            {
                free.add(c);
            }
        }

        int waiting = 0;

        for (int s = 0; s < this.slots.length; s++)
        {
            if (this.slots[s].box == null)
            {
                waiting += 1;
            }
        }

        free.sort(Comparator.comparingDouble((c) -> -candidates.get(c).size));

        if (free.size() > waiting)
        {
            free = new ArrayList<>(free.subList(0, waiting));
        }

        free.sort(Comparator.comparingDouble((c) -> candidates.get(c).order));

        int next = 0;

        for (int s = 0; s < this.slots.length && next < free.size(); s++)
        {
            if (this.slots[s].box == null)
            {
                int c = free.get(next++);

                result[s] = candidates.get(c).box;
                taken[c] = true;
            }
        }
    }

    private void update(List<Candidate> candidates, float[][] result)
    {
        for (int s = 0; s < this.slots.length; s++)
        {
            Slot slot = this.slots[s];

            if (result[s] == null)
            {
                slot.missed += 1;

                continue;
            }

            boolean followed = slot.box != null && slot.missed == 0;

            slot.speedX = followed ? 0.5F * slot.speedX + 0.5F * (centreX(result[s]) - centreX(slot.box)) : 0F;
            slot.speedY = followed ? 0.5F * slot.speedY + 0.5F * (centreY(result[s]) - centreY(slot.box)) : 0F;
            slot.box = result[s];
            slot.missed = 0;

            for (Candidate candidate : candidates)
            {
                if (candidate.box == result[s])
                {
                    if (slot.look == null)
                    {
                        slot.look = candidate.look.clone();
                    }
                    else if (!crowded(candidates, candidate.box))
                    {
                        for (int i = 0; i < slot.look.length; i++)
                        {
                            slot.look[i] = 0.9F * slot.look[i] + 0.1F * candidate.look[i];
                        }
                    }
                }
            }
        }
    }

    private static boolean crowded(List<Candidate> candidates, float[] box)
    {
        for (Candidate other : candidates)
        {
            if (other.box != box && overlap(other.box, box) > 0.3F)
            {
                return true;
            }
        }

        return false;
    }

    public static float overlap(float[] a, float[] b)
    {
        float width = Math.min(a[2], b[2]) - Math.max(a[0], b[0]);
        float height = Math.min(a[3], b[3]) - Math.max(a[1], b[1]);

        if (width <= 0F || height <= 0F)
        {
            return 0F;
        }

        float shared = width * height;

        return shared / (area(a) + area(b) - shared);
    }

    public static float area(float[] box)
    {
        return Math.max(0F, box[2] - box[0]) * Math.max(0F, box[3] - box[1]);
    }

    private static float centreX(float[] box)
    {
        return (box[0] + box[2]) / 2F;
    }

    private static float centreY(float[] box)
    {
        return (box[1] + box[3]) / 2F;
    }

    private static float difference(float[] a, float[] b)
    {
        float shared = 0F;

        for (int i = 0; i < a.length; i++)
        {
            shared += Math.min(a[i], b[i]);
        }

        return 1F - shared;
    }

    private static float[] appearance(DanceImage image, float[] box)
    {
        float[] histogram = new float[BINS * BINS + SHADES];
        float width = box[2] - box[0];
        float height = box[3] - box[1];
        int count = 0;

        for (int y = 0; y < 16; y++)
        {
            float sampleY = box[1] + height * (0.2F + 0.45F * y / 15F);

            for (int x = 0; x < 12; x++)
            {
                float sampleX = box[0] + width * (0.3F + 0.4F * x / 11F);
                float red = image.sampleClamped(sampleX, sampleY, 0);
                float green = image.sampleClamped(sampleX, sampleY, 1);
                float blue = image.sampleClamped(sampleX, sampleY, 2);
                float sum = red + green + blue + 1F;
                int row = Math.min(BINS - 1, (int) (red / sum * BINS));
                int column = Math.min(BINS - 1, (int) (green / sum * BINS));

                histogram[row * BINS + column] += 1F;
                histogram[BINS * BINS + Math.min(SHADES - 1, (int) (sum / 3F / 256F * SHADES))] += 1F;
                count += 2;
            }
        }

        for (int i = 0; i < histogram.length; i++)
        {
            histogram[i] /= count;
        }

        return histogram;
    }

    public static class Sight
    {
        private final List<float[]> boxes;
        private final List<float[]> looks;
        private final boolean cut;

        private Sight(List<float[]> boxes, List<float[]> looks, boolean cut)
        {
            this.boxes = boxes;
            this.looks = looks;
            this.cut = cut;
        }

        public List<float[]> getBoxes()
        {
            return this.boxes;
        }

        public Sight without(List<float[]> claimed, float limit)
        {
            List<float[]> freeBoxes = new ArrayList<>();
            List<float[]> freeLooks = new ArrayList<>();

            for (int i = 0; i < this.boxes.size(); i++)
            {
                boolean taken = false;

                for (float[] other : claimed)
                {
                    taken |= overlap(this.boxes.get(i), other) > limit;
                }

                if (!taken)
                {
                    freeBoxes.add(this.boxes.get(i));
                    freeLooks.add(this.looks.get(i));
                }
            }

            return new Sight(freeBoxes, freeLooks, this.cut);
        }

        public boolean isCut()
        {
            return this.cut;
        }
    }

    private static class Slot
    {
        private float[] box;
        private float[] look;
        private float speedX;
        private float speedY;
        private int missed;
    }

    private static class Candidate
    {
        private final float[] box;
        private final float[] look;
        private final float order;
        private final float size;

        public Candidate(float[] box, float[] look, float order, float size)
        {
            this.box = box;
            this.look = look;
            this.order = order;
            this.size = size;
        }
    }
}
