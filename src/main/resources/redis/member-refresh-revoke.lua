local current = redis.call('HGET', KEYS[1], 'current')
if current == ARGV[1] or redis.call('HEXISTS', KEYS[1], 'used:' .. ARGV[1]) == 1 then
    return redis.call('DEL', KEYS[1])
end

return 0
