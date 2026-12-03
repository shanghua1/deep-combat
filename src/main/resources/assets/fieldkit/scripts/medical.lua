local M = {}
local state = {}
local function socketKind(data,slot)
    local kind=data:getString("med_kind"..slot)
    return (kind and kind~="") and kind or "painkillers"
end
local function layer(self,ctx,n,clip,mode)
    if self.layers[n] == clip then return end
    self.layers[n] = clip
    local track=ctx:getTrack(0,n)
    if clip then ctx:runAnimation(clip,track,false,mode or LOOP,0)
    else ctx:stopAnimation(track) end
end
function M:initialize(ctx)
    ctx:ensureTrackLineSize(1)
    ctx:ensureTracksAmount(0,18)
    self.layers={}
    self.drawn=false
    self.lastPaceTime=nil
    self.phase=-1
    self.hover=-1
end
function M:states() return {state} end
function state.update(self,ctx)
    local data=ctx:getNbtAccessor()
    if not data then return end
    local kit=ctx:getStateMachineParams().kit
    local phase=data:getInt("med_phase")
    local slot=data:getInt("med_slot")
    local kind=kit and socketKind(data,slot) or ctx:getStateMachineParams().kind or "painkillers"
    local veteran=data:getBoolean("med_veteran")
    local main=ctx:getTrack(0,0)
    -- The server advances in 50 ms steps. Hand the visual over at the end
    -- of the authored 1.22 s grab, including on frames between two ticks.
    if self.phase==3 and (phase==3 or phase==4) then
        phase=ctx:isStopped(main) and 4 or 3
    elseif self.phase==4 and phase==3 then
        phase=4
    end
    -- The animation runner supplies normal playback. Advance only the extra
    -- fraction on the opening/use track, using TaCZ's pause-aware clock.
    local bonus = data:getInt("med_speed_bonus")
    if (phase==1 or phase==4) and not veteran and bonus>0 then
        local now=ctx:getCurrentTimestamp()
        if self.phase==phase and self.lastPaceTime and not ctx:isStopped(main) then
            local elapsed=math.max(0,now-self.lastPaceTime)
            ctx:adjustAnimationProgress(main,elapsed*bonus/1000000,false)
        end
        self.lastPaceTime=now
    else self.lastPaceTime=nil end
    if self.phase~=phase then
        self.phase=phase
        self.hover=-1
        local clip
        local n=kit and data:getInt("med_count"..slot) or (data:contains("med_doses") and data:getInt("med_doses") or 6)
        if phase==1 then clip=veteran and "open_unzip_veteran" or "open_unzip_novice"
        elseif phase==2 then clip="open_select_idle"
        elseif phase==3 then clip="grab_slot_"..(slot+1)
        elseif phase==4 and kit then clip=veteran and "use_from_container_veteran" or "use_from_container_novice"
        elseif phase==4 then clip=veteran and "use_veteran" or "use_standalone"
        elseif phase==6 then clip="return_slot_"..(slot+1)
        elseif phase==7 then clip="discard_empty"
        elseif phase==5 then clip="close_zip"
        elseif not self.drawn then
            self.drawn=true
            clip=kit and (math.random(2)==1 and "draw_strap" or "draw_direct") or "draw"
        else clip=kit and "idle_closed" or "idle" end
        if phase==4 and kind=="painkillers" then clip=clip.."_"..n
        elseif kit and (phase==4 or phase==7) and kind~="painkillers" then clip=kind.."_"..clip end
        ctx:runAnimation(clip,main,false,(phase==2 or clip=="idle" or clip=="idle_closed") and LOOP or PLAY_ONCE_STOP,0)
    elseif ctx:isStopped(main) and (phase==0 or phase==2) then
        ctx:runAnimation(phase==2 and "open_select_idle" or (kit and "idle_closed" or "idle"),main,false,LOOP,.1)
    end
    if kit then
        layer(self,ctx,1,(phase==4 or phase==7) and "hide_bag" or nil)
        layer(self,ctx,2,phase~=4 and phase~=7 and "hide_dose" or nil)
        layer(self,ctx,3,"hide_dose_outline")
        for i=1,4 do
            local count=data:getInt("med_count"..(i-1))
            layer(self,ctx,3+i,"count_"..i.."_"..count)
            local item=socketKind(data,i-1)
            local group="s"..i.."_"
            local focus=phase==2 and self.hover==i and count>0
            local outline
            if item=="painkillers" then outline=focus and "hover_"..i or "outline_off_"..i
            else outline=group..item..(focus and "_hover" or "_off") end
            layer(self,ctx,7+i,outline)
            layer(self,ctx,12+i,group.."show_"..item)
        end
        layer(self,ctx,17,"dose_show_"..kind)
        layer(self,ctx,12,kind=="painkillers" and "dose_count_"..data:getInt("med_count"..slot) or nil)
    else
        local n=data:contains("med_doses") and data:getInt("med_doses") or 6
        layer(self,ctx,12,kind=="painkillers" and "dose_count_"..n or nil)
    end
end
function state.transition(self,ctx,input)
    if input=="inspect" and (self.phase==0 or self.phase==2) then
        local kit=ctx:getStateMachineParams().kit
        local clip=kit and (self.phase==2 and "inspect_open" or "inspect_closed") or "inspect"
        ctx:runAnimation(clip,ctx:getTrack(0,0),false,PLAY_ONCE_STOP,.08)
    elseif input=="put_away" then ctx:runAnimation("put_away",ctx:getTrack(0,0),false,PLAY_ONCE_HOLD,.04)
    elseif string.sub(input,1,10)=="med_hover_" then self.hover=tonumber(string.sub(input,11)) or -1 end
end
return M
