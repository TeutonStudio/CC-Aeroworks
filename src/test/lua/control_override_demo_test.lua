local demo = "examples/cc/control-override-demo.lua"

local function run(failure)
  local released, steps = {}, 0
  local env = setmetatable({
    write = function() end,
    print = function() end,
    printError = function() end,
    read = function()
      steps = steps + 1
      return steps == 1 and "2,3,2" or "8"
    end,
    sleep = function()
      if failure == "terminate" or failure == "work failed" then error(failure, 0) end
    end
  }, { __index = _G })
  env.require = function()
    return {
      getChannels = function()
        return {
          { desk = "a", socket = 1, channel = "existing" },
          { desk = "b", socket = 2, channel = "roll" },
          { desk = "c", socket = 2, channel = "pitch" },
        }
      end,
      overrideBatch = function(commands, onlyUnowned)
        assert(onlyUnowned == true and #commands == 2)
        assert(commands[1].desk == "b" and commands[2].desk == "c")
        if failure == "busy" then error(failure, 0) end
        return 2
      end,
      release = function(desk, socket, channel)
        assert(socket == 2 and (desk == "b" and channel == "roll" or desk == "c" and channel == "pitch"))
        released[#released + 1] = desk
        if failure == "release failed" and desk == "b" then error(failure, 0) end
        return true
      end,
    }
  end
  local ok, err = pcall(assert(loadfile(demo, "t", env)))
  assert(ok == (failure == nil) and err == failure, tostring(err))
  assert(table.concat(released, ",") == (failure == "busy" and "" or "b,c"))
end

run()
for _, failure in ipairs({ "terminate", "work failed", "busy", "release failed" }) do run(failure) end
print("control override demo: PASS")
