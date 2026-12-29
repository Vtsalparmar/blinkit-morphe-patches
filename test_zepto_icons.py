from itertools import product
for before in product((False,True),repeat=5):
    for target in range(5):
        state=list(before)
        state[target]=True
        for index in range(5):
            if index!=target:
                state[index]=False
            assert any(state)
        assert state[target] and sum(state)==1
print("160 launcher state transitions passed")
