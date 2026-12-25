package minicraft.compat.awt.image;
public class DataBufferInt extends DataBuffer { private final int[] d; public DataBufferInt(int[] d) { this.d = d; } public int[] getData() { return d; } }
