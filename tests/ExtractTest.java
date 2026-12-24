package app.minicraftplus.android;
import java.io.File; import java.nio.file.*; import java.util.*;
public class ExtractTest {
	public static void main(String[] a) throws Exception {
		File files = new File(a[2]); 
		File dir = AssetExtractor.ensure(files, a[0], 3);
		Path ref = Paths.get(a[1]); int n = 0, bad = 0;
		for (Path p : Files.walk(ref).filter(Files::isRegularFile).collect(java.util.stream.Collectors.toList())) {
			Path got = dir.toPath().resolve(ref.relativize(p).toString());
			n++;
			if (!Files.exists(got) || !Arrays.equals(Files.readAllBytes(p), Files.readAllBytes(got))) { bad++; System.out.println("MISSING/DIFF " + ref.relativize(p)); }
		}
		System.out.println("extracted dir " + dir + ": checked " + n + " upstream files, problems=" + bad);
	}
}
