local current = redis.call('HGET', KEYS[1], 'current')
if not current then
    return 0
end

local used = 'used:' .. ARGV[1]
if current == ARGV[1] then
    local remaining = redis.call('PTTL', KEYS[1])
    if remaining <= 0 then
        return 0
    end

    if redis.call('HEXISTS', KEYS[1], 'usedExpiryApplied') == 0 then
        -- 기존 기록은 개별 만료 시각이 없으므로 연장 전 세션의 만료 시각을 적용한다.
        for _, field in ipairs(redis.call('HKEYS', KEYS[1])) do
            if string.sub(field, 1, 5) == 'used:' then
                redis.call('HPEXPIRE', KEYS[1], remaining, 'NX', 'FIELDS', 1, field)
            end
        end
        redis.call('HSET', KEYS[1], 'usedExpiryApplied', '1')
    end

    redis.call('HSET', KEYS[1], used, '1')
    redis.call('HPEXPIRE', KEYS[1], remaining, 'FIELDS', 1, used)
    redis.call('HSET', KEYS[1], 'current', ARGV[2])
    redis.call('EXPIRE', KEYS[1], ARGV[3])
    return 1
end

if redis.call('HEXISTS', KEYS[1], used) == 1 then
    redis.call('DEL', KEYS[1])
end

return 0
