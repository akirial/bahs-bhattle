package dev.pointless.perftweaks.client;

/** Added to every living entity's render state: what the mob has on its feet (see MobShoes.WORN), or -1. */
public interface ShoeRenderState {
	int perftweaks$getShoes();

	void perftweaks$setShoes(int shoes);
}
