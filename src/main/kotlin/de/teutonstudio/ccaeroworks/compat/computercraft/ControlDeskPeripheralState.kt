package de.teutonstudio.ccaeroworks.compat.computercraft

import com.mred231.aeroworks.content.controls.console.ConsoleBlockEntity
import de.teutonstudio.ccaeroworks.CCAeroworks
import de.teutonstudio.ccaeroworks.compat.aeroworks.DeskInputSnapshot
import de.teutonstudio.ccaeroworks.debug.TouchInputDiagnostics
import de.teutonstudio.ccaeroworks.display.DeskDisplayInput
import de.teutonstudio.ccaeroworks.display.DeskDisplayTouch
import de.teutonstudio.ccaeroworks.display.DisplayBinding
import de.teutonstudio.ccaeroworks.display.DisplayBindings
import de.teutonstudio.ccaeroworks.display.DisplayTouchAccess
import java.util.concurrent.ConcurrentHashMap
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent

object ControlDeskPeripheralState {
    private val active = ConcurrentHashMap.newKeySet<ControlDeskPeripheral>()

    internal fun activate(peripheral: ControlDeskPeripheral) {
        active.add(peripheral)
    }

    internal fun deactivate(peripheral: ControlDeskPeripheral) {
        active.remove(peripheral)
    }

    fun queueImmediateInput(
        desk: ConsoleBlockEntity,
        socket: Int,
        moduleId: String,
        channel: String,
        value: Int
    ) {
        active.forEach { peripheral ->
            if (peripheral.validDesk() !== desk) return@forEach
            peripheral.computers.forEach { computer ->
                computer.queueEvent(
                    CCAeroworks.INPUT_EVENT,
                    *DeskInputEventArguments.create(
                        computer.attachmentName,
                        socket,
                        moduleId,
                        value,
                        channel
                    )
                )
            }

            val previous = peripheral.lastInputs ?: return@forEach
            val updated = previous.toMutableMap()
            val existing = updated[socket]
            val channels = existing?.channels.orEmpty().toMutableMap()
            channels[channel] = value
            updated[socket] = DeskInputSnapshot(moduleId, channels)
            peripheral.lastInputs = updated
        }
    }

    internal fun queueDisplayInput(
        desk: ConsoleBlockEntity,
        input: DeskDisplayInput
    ) {
        if (!DisplayTouchAccess.enabled(desk)) return
        val touch = input.touch
        val handlerPath = (DisplayBindings.get(desk, touch.socket) as? DisplayBinding.LuaHandler)?.path.orEmpty()
        var matchedPeripherals = 0
        var queuedComputers = 0
        active.forEach { peripheral ->
            if (peripheral.validDesk() !== desk) return@forEach
            matchedPeripherals++
            peripheral.computers.forEach { computer ->
                queuedComputers++
                TouchInputDiagnostics.info(
                    "peripheral",
                    "queue ${CCAeroworks.DESK_DISPLAY_INPUT_EVENT} attachment=${computer.attachmentName} desk=${desk.blockPos.toShortString()} socket=${touch.socket} action=${input.action} handler='$handlerPath' pixel=${touch.x},${touch.y} gesture=${input.gestureId} seq=${input.sequence} delta=${input.deltaX},${input.deltaY} direction=${input.directionU},${input.directionV} speed=${input.speed} samples=${input.samples.size} end=${input.isEnd}"
                )
                computer.queueEvent(
                    CCAeroworks.DESK_DISPLAY_INPUT_EVENT,
                    computer.attachmentName,
                    touch.socket,
                    touch.socketName,
                    touch.moduleId,
                    input.action,
                    touch.x,
                    touch.y,
                    touch.width,
                    touch.height,
                    handlerPath,
                    touch.u,
                    touch.v,
                    input.gestureId ?: -1L,
                    input.sequence ?: -1,
                    input.startX ?: touch.x,
                    input.startY ?: touch.y,
                    input.deltaX ?: 0,
                    input.deltaY ?: 0,
                    input.isEnd,
                    input.directionU ?: 0.0,
                    input.directionV ?: 0.0,
                    input.speed ?: 0.0,
                    input.luaSamples()
                )
                if (input.action == "tap") {
                    queueCompatibleTouch(computer, touch)
                }
            }
        }
        TouchInputDiagnostics.info(
            "peripheral",
            "delivery summary desk=${desk.blockPos.toShortString()} socket=${touch.socket}: activePeripherals=${active.size} matched=$matchedPeripherals queuedExternalComputers=$queuedComputers"
        )
    }

    internal fun queueDisplayTouch(desk: ConsoleBlockEntity, touch: DeskDisplayTouch) {
        if (!DisplayTouchAccess.enabled(desk)) return
        active.forEach { peripheral ->
            if (peripheral.validDesk() !== desk) return@forEach
            peripheral.computers.forEach { computer ->
                queueCompatibleTouch(computer, touch)
            }
        }
    }

    private fun queueCompatibleTouch(
        computer: dan200.computercraft.api.peripheral.IComputerAccess,
        touch: DeskDisplayTouch
    ) {
        computer.queueEvent(
            CCAeroworks.DESK_TOUCH_EVENT,
            computer.attachmentName,
            touch.socket,
            touch.socketName,
            touch.moduleId,
            touch.x,
            touch.y,
            touch.width,
            touch.height,
            touch.u,
            touch.v
        )
        computer.queueEvent(
            "monitor_touch",
            computer.attachmentName,
            touch.x,
            touch.y
        )
    }

    @SubscribeEvent
    fun onServerTick(event: ServerTickEvent.Post) {
        active.removeIf { peripheral ->
            if (!peripheral.computers.hasComputers() || peripheral.validDesk() == null) {
                return@removeIf true
            }
            peripheral.refreshTerminal()
            val current = peripheral.snapshotInputs()
            val previous = peripheral.lastInputs
            peripheral.lastInputs = current
            if (previous != null) {
                InputSnapshotDiff.changed(previous, current).forEach { change ->
                    peripheral.computers.forEach { computer ->
                        computer.queueEvent(
                            CCAeroworks.INPUT_EVENT,
                            *DeskInputEventArguments.create(
                                computer.attachmentName,
                                change.socket,
                                change.moduleId,
                                change.value,
                                change.channel
                            )
                        )
                    }
                }
            }
            false
        }
    }
}
