package tv.own.owntv.player

import tv.own.owntv.core.settings.PlayerRemoteOptions

/**
 * The zap step for the dedicated channel keys CH+ / CH−: CH+ ([up]) goes to the next channel (+1)
 * and CH− to the previous one (−1), unless "Swap channel up/down" is on. Next/previous is the
 * channel's position in the list: +1 is the row below.
 */
fun zapDirection(up: Boolean, options: PlayerRemoteOptions): Int = if (up != options.swapChannelKeys) 1 else -1

/**
 * The zap step for D-pad Up / Down in the player. They follow the channel list rather than the
 * CH+ / CH− convention: Up goes to the previous channel (−1, the row above) and Down to the next
 * one (+1, the row below), unless "Swap channel up/down" is on, which flips both key families.
 */
fun dpadZapDirection(up: Boolean, options: PlayerRemoteOptions): Int = if (up != options.swapChannelKeys) -1 else 1

/** Whether number keys type a channel number: the Channel numbers setting and "Number keys tune channels" both on. */
fun numberKeysTune(channelNumbersOn: Boolean, options: PlayerRemoteOptions): Boolean =
    channelNumbersOn && options.numberKeysTune
