package ws.probal.healthdata.loader.run;

import java.util.List;

/** The loader only fills an empty database. Nothing was changed. */
public class DatabaseNotEmptyException extends RuntimeException {

    public DatabaseNotEmptyException(List<String> tables) {
        super("The database already has rows in " + String.join(", ", tables)
                + ". Nothing was loaded. To reload, recreate the local database volume, "
                + "then migrate and load again (see README.md).");
    }
}
