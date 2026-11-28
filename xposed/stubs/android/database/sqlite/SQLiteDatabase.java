package android.database.sqlite;
import android.content.ContentValues;
import android.database.Cursor;
import java.io.Closeable;
public final class SQLiteDatabase implements Closeable {
  public static final int OPEN_READWRITE = 0;
  public static final int CONFLICT_REPLACE = 5;
  public interface CursorFactory {}
  public static SQLiteDatabase openDatabase(String path, CursorFactory factory, int flags) { return null; }
  public Cursor rawQuery(String sql, String[] selectionArgs) { return null; }
  public int delete(String table, String whereClause, String[] whereArgs) { return 0; }
  public long insertWithOnConflict(String table, String nullColumnHack, ContentValues initialValues, int conflictAlgorithm) { return -1L; }
  public void beginTransaction() {}
  public void setTransactionSuccessful() {}
  public void endTransaction() {}
  @Override public void close() {}
}
