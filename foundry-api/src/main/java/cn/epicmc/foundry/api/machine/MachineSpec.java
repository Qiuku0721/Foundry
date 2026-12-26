package cn.epicmc.foundry.api.machine;

/** Capacity per tank and per item buffer. One processing step every interval ticks. */
public record MachineSpec(long energyCapacity, long tankCapacity, int itemCapacity, int interval) {
    public MachineSpec {
        if (energyCapacity < 0 || tankCapacity < 0 || itemCapacity < 0 || interval < 1)
            throw new IllegalArgumentException("Invalid machine capacity or interval");
    }
}
