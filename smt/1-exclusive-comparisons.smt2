; survey file 67: can one Order be both a LargeOrder and a SmallOrder?
(push)
(declare-const amount Int)
(assert (> amount 100))
(assert (<= amount 100))
(check-sat)
(pop)
