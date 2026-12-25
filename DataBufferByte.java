package minicraft.compat.awt.image;
public class DataBufferByte extends DataBuffer { private final byte[] d; public DataBufferByte(byte[] d) { this.d = d; } public byte[] getData() { return d; } }
