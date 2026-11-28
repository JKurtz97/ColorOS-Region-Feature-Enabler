package android.content;
import android.content.pm.PackageManager;
import java.io.File;
public abstract class Context {
  public abstract File getDatabasePath(String name);
  public abstract PackageManager getPackageManager();
}
