-- Purpose: temporarily override one or more discovered native Aeroworks control channels as one batch.
-- Runs on: an embedded ComputerControlDesk computer.
-- Requires: cc_aeroworks.controls and at least one native control channel.
-- Side effect: moves the selected controls briefly, then releases only the overrides acquired by this demo.

local controls = require("cc_aeroworks.controls")

local channels = controls.getChannels()
if #channels == 0 then
  error("No native Aeroworks control channels found in this ControlDesk network", 0)
end

table.sort(channels, function(a, b)
  local left = table.concat({ tostring(a.desk), tostring(a.socket), tostring(a.channel) }, "/")
  local right = table.concat({ tostring(b.desk), tostring(b.socket), tostring(b.channel) }, "/")
  return left < right
end)

print("Native control channels:")
for index, channel in ipairs(channels) do
  print(string.format(
    "  %d) %s / %s / %s (%s)",
    index,
    tostring(channel.desk),
    tostring(channel.socket),
    tostring(channel.channel),
    tostring(channel.module or "unknown module")
  ))
end

local selected = {}
while #selected == 0 do
  write(string.format("Select channel numbers [1-%d], separated by commas: ", #channels))
  local seen = {}
  for token in tostring(read() or ""):gmatch("[^,%s]+") do
    local index = tonumber(token)
    if index and index % 1 == 0 and channels[index] and not seen[index] then
      seen[index] = true
      table.insert(selected, channels[index])
    end
  end
  if #selected == 0 then
    print("No valid channel selected")
  end
end

write("Temporary override value [-15..15, default 8]: ")
local requested = tonumber(read()) or 8
local value = math.max(-15, math.min(15, math.floor(requested)))

local commands = {}
for _, channel in ipairs(selected) do
  table.insert(commands, {
    desk = channel.desk,
    socket = channel.socket,
    channel = channel.channel,
    value = value,
  })
end

local applied = controls.overrideBatch(commands, true)
local ok, err = pcall(function()
  print(string.format("Grouped override active: %d channel(s) = %d", applied, value))
  sleep(2)
end)

local released, releaseError = 0, nil
for _, command in ipairs(commands) do
  local success, result = pcall(controls.release, command.desk, command.socket, command.channel)
  if success then
    if result then released = released + 1 end
  else
    releaseError = releaseError or result
    printError("Could not release control override: " .. tostring(result))
  end
end
print(string.format("Released %d control override(s).", released))

if not ok then error(err, 0) end
if releaseError then error(releaseError, 0) end
