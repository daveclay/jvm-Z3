; amount > 100 beside amount > 50: both can hold, and Z3 names an Order that shows it
(push)
(declare-const amount Int)
(assert (> amount 100))
(assert (> amount 50))
(check-sat)
(get-model)
(pop)
