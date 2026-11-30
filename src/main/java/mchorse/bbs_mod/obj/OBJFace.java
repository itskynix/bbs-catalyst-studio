package mchorse.bbs_mod.obj;

public class OBJFace
{
    public OBJIndexGroup[] idxGroups = new OBJIndexGroup[3];

    public OBJFace(String[] lines)
    {
        for (int i = 0; i < 3; i++)
        {
            this.idxGroups[i] = this.parseLine(lines[i]);
        }
    }

    private OBJIndexGroup parseLine(String line)
    {
        OBJIndexGroup idxGroup = new OBJIndexGroup();
        String[] lineTokens = line.split("/");
        int length = lineTokens.length;

        idxGroup.idxPos = Integer.parseInt(lineTokens[0]) - 1;

        if (length > 1)
        {
            String textCoord = lineTokens[1];

            if (!textCoord.isEmpty())
            {
                idxGroup.idxTextCoord = Integer.parseInt(textCoord) - 1;
            }

            if (length > 2)
            {
                idxGroup.idxVecNormal = Integer.parseInt(lineTokens[2]) - 1;
            }
        }

        return idxGroup;
    }
}