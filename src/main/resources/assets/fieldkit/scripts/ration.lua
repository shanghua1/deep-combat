local M = {}
local state = {}

function M:initialize(ctx)
    ctx:ensureTrackLineSize(1)
    ctx:ensureTracksAmount(0, 2)
    self.drawn = false
    self.phase = -1
end

function M:states() return {state} end

function state.update(self, ctx)
    local data = ctx:getNbtAccessor()
    if not data then return end
    local phase = data:getInt("ration_phase")
    local main = ctx:getTrack(0, 0)

    if self.phase ~= phase then
        self.phase = phase
        local clip
        if phase == 1 then
            clip = "open_can"
        elseif phase == 2 then
            clip = "eat_bite"
        elseif phase == 3 then
            clip = "discard_empty"
        elseif not self.drawn then
            self.drawn = true
            clip = "draw"
        else
            clip = "idle"
        end
        local mode = (clip == "idle") and LOOP or PLAY_ONCE_STOP
        ctx:runAnimation(clip, main, false, mode, 0.04)
    elseif ctx:isStopped(main) and phase == 0 then
        ctx:runAnimation("idle", main, false, LOOP, 0.08)
    end
end

function state.transition(self, ctx, input)
    if input == "inspect" and self.phase == 0 then
        ctx:runAnimation("inspect", ctx:getTrack(0, 0), false, PLAY_ONCE_STOP, 0.08)
    elseif input == "put_away" then
        ctx:runAnimation("put_away", ctx:getTrack(0, 0), false, PLAY_ONCE_HOLD, 0.04)
    end
end

return M
