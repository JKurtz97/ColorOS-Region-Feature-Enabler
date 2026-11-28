package android.content;
import android.content.pm.PackageManager;
import java.io.File;
public class ContextWrapper extends Context {
  protected void attachBaseContext(Context base) {}
  @Override public File getDatabasePath(String name) { return null; }
  @Override public PackageManager getPackageManager() { return null; }
}
