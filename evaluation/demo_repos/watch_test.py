import time
from datetime import datetime
##make

def watch_test():
    print("ArchLens file watcher test started!")

    current_time = datetime.now()
    print(f"File executed at: {current_time}")

    message = "ArchLens detected my code change! Yo!"
    print(message)

    return "Watch test successful"

if __name__ == "__main__":
    result = watch_test()
    print(result)


class OrderDiscountService:
    def apply_discount(self, total: float) -> float:
        return total * 0.9
